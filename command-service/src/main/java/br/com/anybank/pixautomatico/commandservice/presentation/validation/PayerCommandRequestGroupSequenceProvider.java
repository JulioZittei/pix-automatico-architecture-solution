package br.com.anybank.pixautomatico.commandservice.presentation.validation;

import br.com.anybank.pixautomatico.commandservice.presentation.dto.PayerCommandRequest;
import org.hibernate.validator.spi.group.DefaultGroupSequenceProvider;

import java.util.List;

public class PayerCommandRequestGroupSequenceProvider implements DefaultGroupSequenceProvider<PayerCommandRequest> {

    @Override
    public List<Class<?>> getValidationGroups(PayerCommandRequest request) {
        return ProductGroupSequenceSupport.resolveGroups(PayerCommandRequest.class, request);
    }
}
