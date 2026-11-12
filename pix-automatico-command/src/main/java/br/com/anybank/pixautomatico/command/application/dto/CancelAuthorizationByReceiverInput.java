package br.com.anybank.pixautomatico.command.application.dto;

import java.time.Instant;

public record CancelAuthorizationByReceiverInput(
        String messageId,
        String senderIspb,
        String cancellationId,
        String recurrenceId,
        String cancellationReason,
        String cancelerDocument,
        Instant canceledAt
) {
}

