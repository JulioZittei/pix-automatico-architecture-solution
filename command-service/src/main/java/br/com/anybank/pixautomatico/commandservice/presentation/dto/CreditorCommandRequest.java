package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.CreditorCommandRequestGroupSequenceProvider;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.PixAutomaticoGroup;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.group.GroupSequenceProvider;

@GroupSequenceProvider(CreditorCommandRequestGroupSequenceProvider.class)
public record CreditorCommandRequest(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.CNPJ) String document,
        @NotBlank(groups = PixAutomaticoGroup.class) @Pattern(regexp = CommandValidationPatterns.ISPB) String ispb
) {
    public CreditorData toData() {
        return new CreditorData(name, document, ispb);
    }
}
