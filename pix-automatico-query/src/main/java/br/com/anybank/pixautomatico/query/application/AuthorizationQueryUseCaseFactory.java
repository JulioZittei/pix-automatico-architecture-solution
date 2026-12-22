package br.com.anybank.pixautomatico.query.application;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.query.application.usecase.ProductAuthorizationQueryUseCase;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Factory that resolves the product-specific query use case implementation.
 */
public class AuthorizationQueryUseCaseFactory {

    private final Map<ProductType, ProductAuthorizationQueryUseCase> queryServicesByProduct;

    public AuthorizationQueryUseCaseFactory(List<ProductAuthorizationQueryUseCase> queryServices) {
        Objects.requireNonNull(queryServices, "queryServices must not be null");
        Map<ProductType, ProductAuthorizationQueryUseCase> map = new EnumMap<>(ProductType.class);
        for (ProductAuthorizationQueryUseCase service : queryServices) {
            map.put(service.supportedProductType(), service);
        }
        this.queryServicesByProduct = Map.copyOf(map);
    }

    public ProductAuthorizationQueryUseCase resolve(ProductType productType) {
        if (productType == null) {
            throw new DomainValidationException("Product type must not be null");
        }
        ProductAuthorizationQueryUseCase useCase = queryServicesByProduct.get(productType);
        if (useCase == null) {
            throw new DomainValidationException("Query operation is not supported for product type: " + productType);
        }
        return useCase;
    }

    public ProductAuthorizationQueryUseCase resolve(String rawProductType) {
        return resolve(ProductType.fromHeader(rawProductType));
    }
}
