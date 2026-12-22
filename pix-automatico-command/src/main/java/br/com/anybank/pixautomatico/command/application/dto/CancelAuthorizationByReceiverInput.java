package br.com.anybank.pixautomatico.command.application.dto;

import java.time.Instant;

public record CancelAuthorizationByReceiverInput(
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
