package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PartyCancelerDto(
        @NotBlank @Pattern(regexp = RequestValidationPatterns.CPF_OR_CNPJ) String document
) {
}
