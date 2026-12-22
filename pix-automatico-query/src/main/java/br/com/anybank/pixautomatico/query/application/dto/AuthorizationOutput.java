package br.com.anybank.pixautomatico.query.application.dto;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationOutput(
        String productType,
        String recurrenceId,
        String recurrenceUuid,
        String accountUuid,
        String requestId,
        Integer journey,
        String status,
        String recurrenceType,
        String frequency,
        LocalDate firstCollectionDate,
        LocalDate finalCollectionDate,
        boolean mandatory,
        BigDecimal amount,
        BigDecimal maximumAmountFloor,
        CreditorOutput creditor,
        PayerOutput payer,
        DebtorOutput debtor,
        String contractNumber,
        String description,
        String payerMunicipalityCode,
        String rejectionReason,
        String cancellationReason,
        String cancelerDocument,
        Instant recurrenceCreatedAt,
        Instant requestCreatedAt,
        Instant requestExpiresAt,
        Instant updatedAt,
        Instant authorizedAt,
        Instant canceledAt,
        Long version
) {

    public static AuthorizationOutput fromDomain(Authorization auth, String projectedStatus) {
        DebtorOutput debtorOutput = auth.debtor() == null
                ? null
                : new DebtorOutput(auth.debtorName(), auth.debtorDocumentValue());

        return new AuthorizationOutput(
                auth.productType().name(),
                auth.id().value(),
                auth.recurrenceUuid().toString(),
                auth.accountUuid().toString(),
                auth.requestIdValue(),
                auth.journey() == null ? null : auth.journey().number(),
                projectedStatus,
                auth.recurrenceType().name(),
                auth.frequency().name(),
                auth.firstCollectionDate(),
                auth.finalCollectionDate(),
                auth.mandatory(),
                auth.fixedAmountValue(),
                auth.maximumAmountFloorValue(),
                new CreditorOutput(auth.creditorName(), auth.creditorDocumentValue(), auth.creditorIspbValue()),
                new PayerOutput(auth.payerDocumentValue(), auth.payerBranch(), auth.payerAccountNumber(), auth.payerIspbValue()),
                debtorOutput,
                auth.contractNumber(),
                auth.description(),
                auth.payerMunicipalityCodeValue(),
                auth.rejectionReason() == null ? null : auth.rejectionReason().name(),
                auth.cancellationReason() == null ? null : auth.cancellationReason().name(),
                auth.cancelerDocumentValue(),
                auth.recurrenceCreatedAt(),
                auth.requestCreatedAt(),
                auth.requestExpiresAt(),
                auth.updatedAt(),
                auth.authorizedAt(),
                auth.canceledAt(),
                auth.version()
        );
    }
}
