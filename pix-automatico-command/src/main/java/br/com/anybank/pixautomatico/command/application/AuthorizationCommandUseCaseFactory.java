package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationService
public class AuthorizationCommandUseCaseFactory {

    private final Map<ProductType, CreateAuthorizationUseCase> createUseCases = new EnumMap<>(ProductType.class);
    private final Map<ProductType, CancelAuthorizationByPayerUseCase> cancelUseCases = new EnumMap<>(ProductType.class);
    private final Map<ProductType, ConfirmAuthorizationUseCase> confirmUseCases = new EnumMap<>(ProductType.class);
    private final Map<ProductType, RejectAuthorizationUseCase> rejectUseCases = new EnumMap<>(ProductType.class);

    public AuthorizationCommandUseCaseFactory(
            List<CreateAuthorizationUseCase> createServices,
            List<CancelAuthorizationByPayerUseCase> cancelServices,
            List<ConfirmAuthorizationUseCase> confirmServices,
            List<RejectAuthorizationUseCase> rejectServices
    ) {
        createServices.forEach(s -> createUseCases.put(s.supportedProductType(), s));
        cancelServices.forEach(s -> cancelUseCases.put(s.supportedProductType(), s));
        confirmServices.forEach(s -> confirmUseCases.put(s.supportedProductType(), s));
        rejectServices.forEach(s -> rejectUseCases.put(s.supportedProductType(), s));
    }

    public CreateAuthorizationUseCase forCreation(ProductType productType) {
        FieldValidations.requireNonNull(productType, "productType");
        return Optional.ofNullable(createUseCases.get(productType))
                .orElseThrow(() -> new DomainValidationException("Unsupported product type for creation: " + productType));
    }

    public CancelAuthorizationByPayerUseCase forPayerCancellation(ProductType productType) {
        FieldValidations.requireNonNull(productType, "productType");
        return Optional.ofNullable(cancelUseCases.get(productType))
                .orElseThrow(() -> new DomainValidationException("Unsupported product type for cancellation: " + productType));
    }

    public ConfirmAuthorizationUseCase forConfirmation(ProductType productType) {
        FieldValidations.requireNonNull(productType, "productType");
        return Optional.ofNullable(confirmUseCases.get(productType))
                .orElseThrow(() -> new AuthorizationConflictException(
                        "Product " + productType + " is created already active (CONFIRMED) and does not require confirmation"
                ));
    }

    public RejectAuthorizationUseCase forRejection(ProductType productType) {
        FieldValidations.requireNonNull(productType, "productType");
        return Optional.ofNullable(rejectUseCases.get(productType))
                .orElseThrow(() -> new AuthorizationConflictException(
                        "Product " + productType + " is created already active (CONFIRMED) and does not support rejection"
                ));
    }
}
