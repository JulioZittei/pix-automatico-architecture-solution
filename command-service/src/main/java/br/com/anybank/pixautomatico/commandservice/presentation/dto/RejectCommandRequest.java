package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.RejectAuthorizationInput;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record RejectCommandRequest(
        @NotBlank @Pattern(regexp = CommandValidationPatterns.REQUEST_ID) String requestId,
        @NotNull @Min(1) @Max(1) Integer journey,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.USER_REJECTION_REASON) String rejectionReason
) {
    public RejectAuthorizationInput toInput(String idempotencyKey, String recurrenceId) {
        return new RejectAuthorizationInput(idempotencyKey, recurrenceId, requestId, journey, rejectionReason);
    }
}
