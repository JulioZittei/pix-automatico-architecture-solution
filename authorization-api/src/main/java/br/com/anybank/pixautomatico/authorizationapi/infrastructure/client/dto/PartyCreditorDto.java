package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.PartyCreditorDtoGroupSequenceProvider;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.PixAutomaticoGroup;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.group.GroupSequenceProvider;

@JsonInclude(JsonInclude.Include.NON_NULL)
@GroupSequenceProvider(PartyCreditorDtoGroupSequenceProvider.class)
public record PartyCreditorDto(
        @NotBlank @Size(max = 140) String name,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.CNPJ) String document,
        @NotBlank(groups = PixAutomaticoGroup.class) @Pattern(regexp = RequestValidationPatterns.ISPB) String ispb
) {
}
