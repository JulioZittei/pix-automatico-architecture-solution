package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PayerCommandRequest(
        @NotBlank @Pattern(regexp = CommandValidationPatterns.CPF_OR_CNPJ) String document,
        @Pattern(regexp = CommandValidationPatterns.BRANCH_OPTIONAL) String branch,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.ACCOUNT_NUMBER) String accountNumber,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.ISPB) String ispb
) {
    public PayerData toData() {
        return new PayerData(document, branch, accountNumber, ispb);
    }
}

