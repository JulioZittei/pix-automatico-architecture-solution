package br.com.anybank.pixautomatico.command.application.dto;

public record CancelAuthorizationByPayerInput(
        String idempotencyKey,
        String recurrenceId,
        String cancellationReason,
        String cancelerDocument
) {
}

