package br.com.anybank.pixautomatico.command.application.dto;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationStateSnapshot(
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
        Boolean mandatory,
        BigDecimal amount,
        BigDecimal maximumAmountFloor,
        String creditorName,
        String creditorDocument,
        String creditorIspb,
        String payerDocument,
        String payerBranch,
        String payerAccountNumber,
        String payerIspb,
        String debtorName,
        String debtorDocument,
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

    public static AuthorizationStateSnapshot fromAuthorization(Authorization auth, Long effectiveVersion) {
        return new AuthorizationStateSnapshot(
                auth.productType().name(),
                auth.id().value(),
                auth.recurrenceUuid().toString(),
                auth.accountUuid().toString(),
                auth.requestIdValue(),
                auth.journey() == null ? null : auth.journey().number(),
                auth.status().name(),
                auth.recurrenceType().name(),
                auth.frequency().name(),
                auth.firstCollectionDate(),
                auth.finalCollectionDate(),
                auth.mandatory(),
                auth.fixedAmountValue(),
                auth.maximumAmountFloorValue(),
                auth.creditorName(),
                auth.creditorDocumentValue(),
                auth.creditorIspbValue(),
                auth.payerDocumentValue(),
                auth.payerBranch(),
                auth.payerAccountNumber(),
                auth.payerIspbValue(),
                auth.debtorName(),
                auth.debtorDocumentValue(),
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
                effectiveVersion
        );
    }

    public static AuthorizationStateSnapshot fromRejectedRequest(
            ReceiveAuthorizationRequestInput input,
            UUID recurrenceUuid,
            RejectionReason reason,
            Instant now
    ) {
        PayerData payer = input.payer();
        CreditorData creditor = input.creditor();
        DebtorData debtor = input.debtor();
        String accountUuid = resolveAccountUuid(payer);
        return new AuthorizationStateSnapshot(
                "PIX_AUTOMATICO",
                input.recurrenceId(),
                recurrenceUuid.toString(),
                accountUuid,
                input.requestId(),
                1,
                "REJECTED",
                input.recurrenceType(),
                input.frequency(),
                input.firstCollectionDate(),
                input.finalCollectionDate(),
                input.mandatory(),
                input.amount(),
                input.maximumAmountFloor(),
                creditor == null ? null : creditor.name(),
                creditor == null ? null : creditor.document(),
                creditor == null ? null : creditor.ispb(),
                payer == null ? null : payer.document(),
                payer == null ? null : payer.branch(),
                payer == null ? null : payer.accountNumber(),
                payer == null ? null : payer.ispb(),
                debtor == null ? null : debtor.name(),
                debtor == null ? null : debtor.document(),
                input.contractNumber(),
                input.description(),
                null,
                reason.name(),
                null,
                null,
                input.recurrenceCreatedAt(),
                input.requestCreatedAt(),
                input.requestExpiresAt(),
                now,
                null,
                null,
                null
        );
    }

    public static AuthorizationStateSnapshot fromRejectedCancellation(
            CancelAuthorizationByReceiverInput input,
            UUID recurrenceUuid,
            Authorization existing,
            RejectionReason reason,
            Instant now
    ) {
        if (existing != null) {
            return new AuthorizationStateSnapshot(
                    existing.productType().name(),
                    existing.id().value(),
                    existing.recurrenceUuid().toString(),
                    existing.accountUuid().toString(),
                    existing.requestIdValue(),
                    existing.journey() == null ? null : existing.journey().number(),
                    existing.status().name(),
                    existing.recurrenceType().name(),
                    existing.frequency().name(),
                    existing.firstCollectionDate(),
                    existing.finalCollectionDate(),
                    existing.mandatory(),
                    existing.fixedAmountValue(),
                    existing.maximumAmountFloorValue(),
                    existing.creditorName(),
                    existing.creditorDocumentValue(),
                    existing.creditorIspbValue(),
                    existing.payerDocumentValue(),
                    existing.payerBranch(),
                    existing.payerAccountNumber(),
                    existing.payerIspbValue(),
                    existing.debtorName(),
                    existing.debtorDocumentValue(),
                    existing.contractNumber(),
                    existing.description(),
                    existing.payerMunicipalityCodeValue(),
                    reason.name(),
                    existing.cancellationReason() == null ? input.cancellationReason() : existing.cancellationReason().name(),
                    existing.cancelerDocumentValue() == null ? input.cancelerDocument() : existing.cancelerDocumentValue(),
                    existing.recurrenceCreatedAt(),
                    existing.requestCreatedAt(),
                    existing.requestExpiresAt(),
                    now,
                    existing.authorizedAt(),
                    existing.canceledAt(),
                    existing.version()
            );
        }
        return new AuthorizationStateSnapshot(
                "PIX_AUTOMATICO",
                input.recurrenceId(),
                recurrenceUuid.toString(),
                null,
                input.cancellationId(),
                null,
                "REJECTED",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                input.senderIspb(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                reason.name(),
                input.cancellationReason(),
                input.cancelerDocument(),
                null,
                null,
                null,
                now,
                null,
                input.canceledAt(),
                null
        );
    }

    private static String resolveAccountUuid(PayerData payer) {
        if (payer == null || payer.branch() == null || payer.accountNumber() == null) {
            return null;
        }
        if (payer.branch().isBlank() || payer.accountNumber().isBlank()) {
            return null;
        }
        return DeterministicUuid.fromPayerAccount(new PayerAccount(payer.branch(), payer.accountNumber())).toString();
    }
}

