package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

import java.time.Clock;

@ApplicationService
public class EmprestimoCreateAuthorizationCommandService extends AbstractActiveProductCreateAuthorizationService {

    public EmprestimoCreateAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        super(authorizations, unitOfWork, clock);
    }

    @Override
    public ProductType supportedProductType() {
        return ProductType.EMPRESTIMO;
    }

    @Override
    protected String createdEventType() {
        return "EMPRESTIMO_AUTHORIZATION_CREATED";
    }
}
