package br.com.anybank.pixautomatico.authorizationapi.presentation.validation;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.PartyCreditorDto;
import org.hibernate.validator.spi.group.DefaultGroupSequenceProvider;

import java.util.List;

public class PartyCreditorDtoGroupSequenceProvider implements DefaultGroupSequenceProvider<PartyCreditorDto> {

    @Override
    public List<Class<?>> getValidationGroups(PartyCreditorDto request) {
        return ProductGroupSequenceSupport.resolveGroups(PartyCreditorDto.class, request);
    }
}
