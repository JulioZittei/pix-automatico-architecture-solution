package br.com.anybank.pixautomatico.command.application.dto;

public record ExpireAuthorizationInput(
        String idempotencyKey,
        String recurrenceId,
        String requestId
) {
}
