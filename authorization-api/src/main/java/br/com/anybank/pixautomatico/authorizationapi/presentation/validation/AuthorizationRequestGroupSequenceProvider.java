package br.com.anybank.pixautomatico.authorizationapi.presentation.validation;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationRequest;
import org.hibernate.validator.spi.group.DefaultGroupSequenceProvider;

import java.util.List;

public class AuthorizationRequestGroupSequenceProvider implements DefaultGroupSequenceProvider<AuthorizationRequest> {

    @Override
    public List<Class<?>> getValidationGroups(AuthorizationRequest request) {
        return ProductGroupSequenceSupport.resolveGroups(AuthorizationRequest.class, request);
    }
}
