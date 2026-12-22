package br.com.anybank.pixautomatico.commandservice.presentation.validation;

import br.com.anybank.pixautomatico.commandservice.presentation.dto.QrCodeCommandRequest;
import org.hibernate.validator.spi.group.DefaultGroupSequenceProvider;

import java.util.List;

public class QrCodeCommandRequestGroupSequenceProvider implements DefaultGroupSequenceProvider<QrCodeCommandRequest> {

    @Override
    public List<Class<?>> getValidationGroups(QrCodeCommandRequest request) {
        return ProductGroupSequenceSupport.resolveGroups(QrCodeCommandRequest.class, request);
    }
}
