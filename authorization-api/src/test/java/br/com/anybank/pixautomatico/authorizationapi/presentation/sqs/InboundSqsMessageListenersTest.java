package br.com.anybank.pixautomatico.authorizationapi.presentation.sqs;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.CommandServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CommandResultResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.config.SqsQueuesProperties;
import io.awspring.cloud.sqs.operations.SqsOperations;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InboundSqsMessageListenersTest {

    @Mock
    private CommandServiceClient commandClient;

    @Mock
    private SqsOperations sqsOperations;

    private InboundSqsMessageListeners listeners;

    @BeforeEach
    void setUp() {
        SqsQueuesProperties props = new SqsQueuesProperties(
                "authorization-request-inbound",
                "authorization-request-inbound-dlq",
                "cancellation-request-inbound",
                "cancellation-request-inbound-dlq",
                "authorization-response-inbound",
                "authorization-response-inbound-dlq"
        );
        InboundDlqPublisher dlqPublisher = new InboundDlqPublisher(sqsOperations);
        listeners = new InboundSqsMessageListeners(commandClient, dlqPublisher, props, JsonMapper.builder().build());
    }

    @Test
    void shouldConsumeValidInboundMessagesAndDelegateToCommandService() {
        when(commandClient.receiveAuthorizationRequest(any())).thenReturn(ResponseEntity.status(HttpStatus.CREATED).build());
        when(commandClient.cancelByReceiver(any())).thenReturn(ResponseEntity.status(HttpStatus.CREATED).build());
        when(commandClient.acknowledgeByReceiver(any())).thenReturn(ResponseEntity.status(HttpStatus.CREATED).build());

        listeners.onAuthorizationRequest("""
                {
                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV1",
                  "senderIspb": "12345678",
                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                  "requestId": "SC1234567820260501ABCDEFGHIJK",
                  "recurrenceType": "RCUR",
                  "frequency": "MNTH",
                  "firstCollectionDate": "2026-06-01",
                  "mandatory": false,
                  "amount": 99.90,
                  "creditor": {"name": "Academia", "document": "11222333000181", "ispb": "12345678"},
                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456", "ispb": "87654321"},
                  "contractNumber": "CT-001",
                  "recurrenceCreatedAt": "2026-05-01T10:00:00Z",
                  "requestCreatedAt": "2026-05-01T10:00:00Z",
                  "requestExpiresAt": "2026-05-15T10:00:00Z"
                }
                """);

        listeners.onCancellationRequest("""
                {
                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV1",
                  "senderIspb": "12345678",
                  "cancellationId": "IC1234567820260501ABCDEFGHIJK",
                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                  "requestId": "SC1234567820260501ABCDEFGHIJK",
                  "cancellationReason": "SLCR",
                  "canceler": {"document": "11222333000181"},
                  "canceledAt": "2026-05-02T10:00:00Z"
                }
                """);

        listeners.onCancellationRequest("""
                {
                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV2",
                  "senderIspb": "12345678",
                  "cancellationId": "IC1234567820260501ABCDEFGHIJL",
                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                  "cancellationReason": "SLCR",
                  "cancelerDocument": "11222333000181"
                }
                """);

        listeners.onAuthorizationResponse("""
                {
                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV3",
                  "senderIspb": "12345678",
                  "statusInformationId": "IS1234567820260501ABCDEFGHIJK",
                  "originalMessageReferenceId": "IS8765432120260501ABCDEFGHIJK",
                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                  "accepted": true
                }
                """);

        verify(commandClient).receiveAuthorizationRequest(any());
        verify(commandClient).acknowledgeByReceiver(any());
    }

    @Test
    void shouldRouteMalformedOr4xxMessagesToInboundDlqAndRethrow5xx() {
        listeners.onAuthorizationRequest("{not-valid-json");
        verify(sqsOperations).send("authorization-request-inbound-dlq", "{not-valid-json");

        when(commandClient.acknowledgeByReceiver(any())).thenThrow(HttpClientErrorException.create(
                HttpStatus.BAD_REQUEST, "Bad Request", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8
        ));
        listeners.onAuthorizationResponse("{\"recurrenceId\":\"INVALID\"}");
        verify(sqsOperations).send("authorization-response-inbound-dlq", "{\"recurrenceId\":\"INVALID\"}");

        when(commandClient.cancelByReceiver(any())).thenThrow(HttpServerErrorException.create(
                HttpStatus.SERVICE_UNAVAILABLE, "Unavailable", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8
        ));
        assertThatThrownBy(() -> listeners.onCancellationRequest("{\"recurrenceId\":\"RR1234567820260501ABCDEFGHIJK\"}"))
                .isInstanceOf(HttpServerErrorException.class);
    }
}

