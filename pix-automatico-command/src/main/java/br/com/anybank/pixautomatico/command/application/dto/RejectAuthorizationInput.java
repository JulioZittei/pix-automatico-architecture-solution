package br.com.anybank.pixautomatico.command.application.dto;

public record RejectAuthorizationInput(
        String idempotencyKey,
        String recurrenceId,
        Integer journey,
        String rejectionReason
) {
}

