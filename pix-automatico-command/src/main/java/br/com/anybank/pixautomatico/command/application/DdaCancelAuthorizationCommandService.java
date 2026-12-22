package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

import java.time.Clock;

@ApplicationService
public class DdaCancelAuthorizationCommandService extends AbstractInternalProductCancelAuthorizationService {

    public DdaCancelAuthorizationCommandService(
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
    protected String canceledEventType() {
        return "DDA_AUTHORIZATION_CANCELED_BY_PAYER";
    }
}
