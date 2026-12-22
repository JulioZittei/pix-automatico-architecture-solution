package br.com.anybank.pixautomatico.commandservice.presentation.validation;

import br.com.anybank.pixautomatico.commandservice.presentation.dto.CreditorCommandRequest;
import org.hibernate.validator.spi.group.DefaultGroupSequenceProvider;

import java.util.List;

public class CreditorCommandRequestGroupSequenceProvider implements DefaultGroupSequenceProvider<CreditorCommandRequest> {

    @Override
    public List<Class<?>> getValidationGroups(CreditorCommandRequest request) {
        return ProductGroupSequenceSupport.resolveGroups(CreditorCommandRequest.class, request);
    }
}
