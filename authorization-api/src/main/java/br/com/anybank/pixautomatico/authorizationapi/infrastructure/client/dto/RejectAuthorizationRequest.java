package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record RejectAuthorizationRequest(
        @NotBlank @Pattern(regexp = RequestValidationPatterns.REQUEST_ID) String requestId,
        @NotNull @Min(1) @Max(1) Integer journey,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.USER_REJECTION_REASON) String rejectionReason
) {
}
