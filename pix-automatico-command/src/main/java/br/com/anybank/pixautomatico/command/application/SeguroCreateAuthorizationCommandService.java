package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

import java.time.Clock;

@ApplicationService
public class SeguroCreateAuthorizationCommandService extends AbstractActiveProductCreateAuthorizationService {

    public SeguroCreateAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        super(authorizations, unitOfWork, clock);
    }

    @Override
    public ProductType supportedProductType() {
        return ProductType.SEGURO;
    }

    @Override
    protected String createdEventType() {
        return "SEGURO_AUTHORIZATION_CREATED";
    }
}
