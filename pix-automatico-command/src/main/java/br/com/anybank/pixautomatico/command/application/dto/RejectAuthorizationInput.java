package br.com.anybank.pixautomatico.command.application.dto;

public record RejectAuthorizationInput(
        String idempotencyKey,
        String recurrenceId,
        String requestId,
        Integer journey,
        String rejectionReason
) {
}
