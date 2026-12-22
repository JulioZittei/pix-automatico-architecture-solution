package br.com.anybank.pixautomatico.query.application;

import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.query.infrastructure.persistence.AuthorizationsQueryProvider;

import java.time.Clock;

public class AuthorizationQueryService extends AbstractProductAuthorizationQueryService {

    public AuthorizationQueryService(AuthorizationsQueryProvider queryProvider, Clock clock) {
        super(queryProvider, clock);
    }

    @Override
    public ProductType supportedProductType() {
        return ProductType.PIX_AUTOMATICO;
    }
}
