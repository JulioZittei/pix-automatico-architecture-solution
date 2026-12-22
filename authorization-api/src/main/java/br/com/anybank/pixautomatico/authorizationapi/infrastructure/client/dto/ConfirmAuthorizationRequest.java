package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ConfirmAuthorizationRequest(
        @NotBlank @Pattern(regexp = RequestValidationPatterns.CONFIRM_REQUEST_OR_STATUS_ID) String requestId,
        @NotNull @Min(1) @Max(4) Integer journey,
        @Pattern(regexp = RequestValidationPatterns.MUNICIPALITY_OPTIONAL) String payerMunicipalityCode
) {
}
