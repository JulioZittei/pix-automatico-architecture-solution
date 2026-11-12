package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.DebtorData;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DebtorCommandRequest(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.CPF_OR_CNPJ) String document
) {
    public DebtorData toData() {
        return new DebtorData(name, document);
    }
}

