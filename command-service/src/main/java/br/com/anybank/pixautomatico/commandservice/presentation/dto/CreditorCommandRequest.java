package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreditorCommandRequest(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.CNPJ) String document,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.ISPB) String ispb
) {
    public CreditorData toData() {
        return new CreditorData(name, document, ispb);
    }
}

