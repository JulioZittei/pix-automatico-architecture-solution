package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByPayerInput;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PayerCancelCommandRequest(
        @NotBlank @Pattern(regexp = CommandValidationPatterns.PAYER_CANCELLATION_REASON) String cancellationReason,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.CPF_OR_CNPJ) String cancelerDocument
) {
    public CancelAuthorizationByPayerInput toInput(String idempotencyKey, String recurrenceId) {
        return new CancelAuthorizationByPayerInput(idempotencyKey, recurrenceId, cancellationReason, cancelerDocument);
    }
}
