package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

import java.time.Clock;

@ApplicationService
public class DdaCreateAuthorizationCommandService extends AbstractActiveProductCreateAuthorizationService {

    public DdaCreateAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        super(authorizations, unitOfWork, clock);
    }

    @Override
    public ProductType supportedProductType() {
        return ProductType.DDA;
    }

    @Override
    protected String createdEventType() {
        return "DDA_AUTHORIZATION_CREATED";
    }
}
