package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.ConfirmAuthorizationInput;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ConfirmCommandRequest(
        @NotBlank @Pattern(regexp = CommandValidationPatterns.CONFIRM_REQUEST_OR_STATUS_ID) String requestId,
        @NotNull @Min(1) @Max(4) Integer journey,
        @Pattern(regexp = CommandValidationPatterns.MUNICIPALITY_OPTIONAL) String payerMunicipalityCode
) {
    public ConfirmAuthorizationInput toInput(String idempotencyKey, String recurrenceId) {
        return new ConfirmAuthorizationInput(idempotencyKey, recurrenceId, requestId, journey, payerMunicipalityCode);
    }
}
