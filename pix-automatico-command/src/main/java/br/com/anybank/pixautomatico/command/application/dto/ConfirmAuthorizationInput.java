package br.com.anybank.pixautomatico.command.application.dto;

public record ConfirmAuthorizationInput(
        String idempotencyKey,
        String recurrenceId,
        String requestId,
        Integer journey,
        String payerMunicipalityCode
) {
}
