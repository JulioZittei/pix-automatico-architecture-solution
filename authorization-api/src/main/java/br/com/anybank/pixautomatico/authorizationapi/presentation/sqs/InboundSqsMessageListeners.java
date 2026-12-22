package br.com.anybank.pixautomatico.authorizationapi.presentation.sqs;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.CommandServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationRequestPayload;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationResponseInboundPayload;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.ReceiverCancellationInboundPayload;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.config.SqsQueuesProperties;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class InboundSqsMessageListeners {

    private final CommandServiceClient commandClient;
    private final InboundDlqPublisher dlqPublisher;
    private final SqsQueuesProperties queuesProperties;
    private final JsonMapper jsonMapper;

    @SqsListener("${app.sqs.queues.authorization-request-inbound:authorization-request-inbound}")
    public void onAuthorizationRequest(String rawPayload) {
        processOrSendToDlq(rawPayload, queuesProperties.authorizationRequestInboundDlq(), () -> {
            AuthorizationRequestPayload payload = jsonMapper.readValue(rawPayload, AuthorizationRequestPayload.class);
            log.info("Consumed inbound authorization request recurrenceId={} requestId={}",
                    payload.recurrenceId(), payload.requestId());
            commandClient.receiveAuthorizationRequest(payload);
        });
    }

    @SqsListener("${app.sqs.queues.cancellation-request-inbound:cancellation-request-inbound}")
    public void onCancellationRequest(String rawPayload) {
        processOrSendToDlq(rawPayload, queuesProperties.cancellationRequestInboundDlq(), () -> {
            ReceiverCancellationInboundPayload payload = jsonMapper.readValue(
                    rawPayload,
                    ReceiverCancellationInboundPayload.class
            );
            log.info("Consumed inbound cancellation request recurrenceId={} requestId={} cancellationId={}",
                    payload.recurrenceId(), payload.requestId(), payload.cancellationId());
            commandClient.cancelByReceiver(payload.toCommandDto());
        });
    }

    @SqsListener("${app.sqs.queues.authorization-response-inbound:authorization-response-inbound}")
    public void onAuthorizationResponse(String rawPayload) {
        processOrSendToDlq(rawPayload, queuesProperties.authorizationResponseInboundDlq(), () -> {
            AuthorizationResponseInboundPayload payload = jsonMapper.readValue(
                    rawPayload,
                    AuthorizationResponseInboundPayload.class
            );
            log.info("Consumed inbound authorization response recurrenceId={} statusInfoId={}",
                    payload.recurrenceId(), payload.statusInformationId());
            commandClient.acknowledgeByReceiver(payload);
        });
    }

    private void processOrSendToDlq(String rawPayload, String dlqQueueName, Runnable action) {
        try {
            action.run();
        } catch (JacksonException | DomainValidationException | HttpClientErrorException ex) {
            dlqPublisher.publish(dlqQueueName, rawPayload, ex);
        }
    }
}

