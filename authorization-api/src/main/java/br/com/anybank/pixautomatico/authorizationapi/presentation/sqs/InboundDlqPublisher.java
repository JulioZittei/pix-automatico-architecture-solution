package br.com.anybank.pixautomatico.authorizationapi.presentation.sqs;

import io.awspring.cloud.sqs.operations.SqsOperations;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class InboundDlqPublisher {

    private final SqsOperations sqsOperations;

    public void publish(String dlqQueueName, String rawPayload, Exception cause) {
        log.warn("Routing unprocessable inbound message to DLQ queue={} reason={}",
                dlqQueueName, cause.getMessage());
        sqsOperations.send(dlqQueueName, rawPayload);
    }
}

