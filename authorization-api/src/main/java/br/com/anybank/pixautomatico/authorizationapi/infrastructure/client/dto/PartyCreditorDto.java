package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PartyCreditorDto(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.CNPJ) String document,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.ISPB) String ispb
) {
}
