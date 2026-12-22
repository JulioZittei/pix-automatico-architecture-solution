package br.com.anybank.pixautomatico.query.application;

import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationStatus;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationOutput;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationSummaryOutput;
import br.com.anybank.pixautomatico.query.application.usecase.ProductAuthorizationQueryUseCase;
import br.com.anybank.pixautomatico.query.infrastructure.persistence.AuthorizationsQueryProvider;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@RequiredArgsConstructor
public abstract class AbstractProductAuthorizationQueryService implements ProductAuthorizationQueryUseCase {

    private final AuthorizationsQueryProvider queryProvider;
    private final Clock clock;

    @Override
    public AuthorizationOutput findByRecurrenceId(String rawRecurrenceId) {
        RecurrenceId recurrenceId = parseRecurrenceId(rawRecurrenceId);
        Authorization authorization = queryProvider.findByRecurrenceId(recurrenceId)
                .filter(auth -> auth.productType() == supportedProductType())
                .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));
        return toDetailedOutput(authorization);
    }

    @Override
    public AuthorizationOutput findByRecurrenceAndRequestId(String rawRecurrenceId, String rawRequestId) {
        RecurrenceId recurrenceId = parseRecurrenceId(rawRecurrenceId);
        String validatedRequestId = validateSortKey(rawRequestId);
        Authorization authorization = queryProvider.findByRecurrenceAndRequestId(recurrenceId, validatedRequestId)
                .filter(auth -> auth.productType() == supportedProductType())
                .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));
        return toDetailedOutput(authorization);
    }

    @Override
    public AuthorizationOutput findByRecurrenceAndAccount(String rawRecurrenceId, String branch, String accountNumber) {
        RecurrenceId recurrenceId = parseRecurrenceId(rawRecurrenceId);
        PayerAccount payerAccount = new PayerAccount(branch, accountNumber);
        Authorization authorization = queryProvider.findByRecurrenceAndAccount(recurrenceId, payerAccount)
                .filter(auth -> auth.productType() == supportedProductType())
                .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));
        return toDetailedOutput(authorization);
    }

    private RecurrenceId parseRecurrenceId(String rawRecurrenceId) {
        if (supportedProductType() == ProductType.PIX_AUTOMATICO) {
            return RecurrenceId.forPixAutomatico(rawRecurrenceId);
        }
        return new RecurrenceId(rawRecurrenceId);
    }

    private static String validateSortKey(String rawRequestId) {
        String nonBlank = FieldValidations.requireNonBlank(rawRequestId, "requestId");
        if (nonBlank.startsWith("SC")) {
            return new RequestId(nonBlank).value();
        }
        return new StatusInformationId(nonBlank).value();
    }

    @Override
    public List<AuthorizationSummaryOutput> listByPayerDocumentAndStatus(String rawPayerDocument, String rawStatus) {
        Document payerDocument = new Document(rawPayerDocument);
        AuthorizationStatus filterStatus = parseOptionalStatus(rawStatus);
        Instant now = Instant.now(clock);
        ProductType expectedProduct = supportedProductType();

        return queryProvider.listByPayerDocumentAndStatus(payerDocument, filterStatus).stream()
                .filter(auth -> auth.productType() == expectedProduct)
                .map(auth -> AuthorizationSummaryOutput.fromDomain(auth, resolveEffectiveStatus(auth, now)))
                .filter(summary -> filterStatus == null || summary.status().equals(filterStatus.name()))
                .toList();
    }

    private AuthorizationOutput toDetailedOutput(Authorization authorization) {
        Instant now = Instant.now(clock);
        String effectiveStatus = resolveEffectiveStatus(authorization, now);
        return AuthorizationOutput.fromDomain(authorization, effectiveStatus);
    }

    private static String resolveEffectiveStatus(Authorization authorization, Instant now) {
        if (authorization.status() == AuthorizationStatus.PENDING
                && authorization.requestExpiresAt() != null
                && !now.isBefore(authorization.requestExpiresAt())) {
            return AuthorizationStatus.EXPIRED.name();
        }
        return authorization.status().name();
    }

    private static AuthorizationStatus parseOptionalStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return null;
        }
        return Arrays.stream(AuthorizationStatus.values())
                .filter(item -> item.name().equals(rawStatus.trim()))
                .findFirst()
                .orElseThrow(() -> new DomainValidationException("Invalid status filter: " + rawStatus));
    }
}
