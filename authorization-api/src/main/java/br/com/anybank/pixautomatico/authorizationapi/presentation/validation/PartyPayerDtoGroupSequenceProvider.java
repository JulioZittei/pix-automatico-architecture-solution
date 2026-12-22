package br.com.anybank.pixautomatico.authorizationapi.presentation.validation;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.PartyPayerDto;
import org.hibernate.validator.spi.group.DefaultGroupSequenceProvider;

import java.util.List;

public class PartyPayerDtoGroupSequenceProvider implements DefaultGroupSequenceProvider<PartyPayerDto> {

    @Override
    public List<Class<?>> getValidationGroups(PartyPayerDto request) {
        return ProductGroupSequenceSupport.resolveGroups(PartyPayerDto.class, request);
    }
}
