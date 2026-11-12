package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PartyPayerDto(
        @NotBlank @Pattern(regexp = RequestValidationPatterns.CPF_OR_CNPJ) String document,
        @Pattern(regexp = RequestValidationPatterns.BRANCH_OPTIONAL) String branch,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.ACCOUNT_NUMBER) String accountNumber,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.ISPB) String ispb
) {
}
