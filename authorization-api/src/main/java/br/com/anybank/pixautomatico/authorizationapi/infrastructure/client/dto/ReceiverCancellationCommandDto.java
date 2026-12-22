package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import java.time.Instant;

public record ReceiverCancellationCommandDto(
        String messageId,
        String senderIspb,
        String cancellationId,
        String recurrenceId,
        String requestId,
        String cancellationReason,
        String cancelerDocument,
        Instant canceledAt
) {
}

