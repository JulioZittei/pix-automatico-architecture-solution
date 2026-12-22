package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.PartyPayerDtoGroupSequenceProvider;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.PixAutomaticoGroup;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.hibernate.validator.group.GroupSequenceProvider;

@JsonInclude(JsonInclude.Include.NON_NULL)
@GroupSequenceProvider(PartyPayerDtoGroupSequenceProvider.class)
public record PartyPayerDto(
        @NotBlank @Pattern(regexp = RequestValidationPatterns.CPF_OR_CNPJ) String document,
        @Pattern(regexp = RequestValidationPatterns.BRANCH_OPTIONAL) String branch,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.ACCOUNT_NUMBER) String accountNumber,
        @NotBlank(groups = PixAutomaticoGroup.class) @Pattern(regexp = RequestValidationPatterns.ISPB) String ispb
) {
}
