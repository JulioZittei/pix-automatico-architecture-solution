package br.com.anybank.pixautomatico.command.application.dto;

public record ConfirmAuthorizationInput(
        String idempotencyKey,
        String recurrenceId,
        Integer journey,
        String payerMunicipalityCode
) {
}

