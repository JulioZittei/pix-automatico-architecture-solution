package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;

import java.time.Instant;

public final class AuthorizationFactory {

    private AuthorizationFactory() {
    }

    public static Authorization createActiveConsent(
            ProductType productType,
            RecurrenceId recurrenceId,
            Frequency frequency,
            CollectionDates collectionDates,
            AmountPolicy amountPolicy,
            Creditor creditor,
            Payer payer,
            Debtor debtor,
            ContractReference contractReference,
            Instant recurrenceCreatedAt,
            Instant activatedAt
    ) {
        FieldValidations.requireNonNull(productType, "productType");
        return switch (productType) {
            case DDA -> DdaAuthorization.activateElectronicDebtorConsent(
                    recurrenceId,
                    frequency,
                    collectionDates,
                    amountPolicy,
                    creditor,
                    payer,
                    debtor,
                    contractReference,
                    recurrenceCreatedAt,
                    activatedAt
            );
            case SEGURO -> SeguroAuthorization.activatePolicyConsent(
                    recurrenceId,
                    frequency,
                    collectionDates,
                    amountPolicy,
                    creditor,
                    payer,
                    debtor,
                    contractReference,
                    recurrenceCreatedAt,
                    activatedAt
            );
            case EMPRESTIMO -> EmprestimoAuthorization.approveLoanInstallmentConsent(
                    recurrenceId,
                    frequency,
                    collectionDates,
                    amountPolicy,
                    creditor,
                    payer,
                    debtor,
                    contractReference,
                    recurrenceCreatedAt,
                    activatedAt
            );
            case PIX_AUTOMATICO -> throw new DomainValidationException(
                    "PIX_AUTOMATICO must be created as PENDING via scanQrCode or receiveRequest"
            );
        };
    }

    public static Authorization reconstitute(
            ProductType productType,
            RecurrenceId id,
            RequestId requestId,
            StatusInformationId statusInformationId,
            StatusInformationId confirmationStatusInformationId,
            JourneyType journey,
            AuthorizationStatus status,
            RecurrenceType recurrenceType,
            Frequency frequency,
            CollectionDates collectionDates,
            boolean mandatory,
            AmountPolicy amountPolicy,
            Creditor creditor,
            Payer payer,
            Debtor debtor,
            ContractReference contractReference,
            MunicipalityCode payerMunicipalityCode,
            RejectionReason rejectionReason,
            CancellationReason cancellationReason,
            Document cancelerDocument,
            Instant recurrenceCreatedAt,
            Instant requestCreatedAt,
            Instant requestExpiresAt,
            Instant updatedAt,
            Instant authorizedAt,
            Instant canceledAt,
            Long version
    ) {
        ProductType resolvedType = productType == null ? ProductType.PIX_AUTOMATICO : productType;
        return switch (resolvedType) {
            case PIX_AUTOMATICO -> new PixAutomaticoAuthorization(
                    id,
                    requestId,
                    statusInformationId,
                    confirmationStatusInformationId,
                    journey,
                    status,
                    recurrenceType,
                    frequency,
                    collectionDates,
                    mandatory,
                    amountPolicy,
                    creditor,
                    payer,
                    debtor,
                    contractReference,
                    payerMunicipalityCode,
                    rejectionReason,
                    cancellationReason,
                    cancelerDocument,
                    recurrenceCreatedAt,
                    requestCreatedAt,
                    requestExpiresAt,
                    updatedAt,
                    authorizedAt,
                    canceledAt,
                    version
            );
            case DDA -> new DdaAuthorization(
                    id,
                    requestId,
                    statusInformationId,
                    confirmationStatusInformationId,
                    journey,
                    status,
                    recurrenceType,
                    frequency,
                    collectionDates,
                    mandatory,
                    amountPolicy,
                    creditor,
                    payer,
                    debtor,
                    contractReference,
                    payerMunicipalityCode,
                    rejectionReason,
                    cancellationReason,
                    cancelerDocument,
                    recurrenceCreatedAt,
                    requestCreatedAt,
                    requestExpiresAt,
                    updatedAt,
                    authorizedAt,
                    canceledAt,
                    version
            );
            case SEGURO -> new SeguroAuthorization(
                    id,
                    requestId,
                    statusInformationId,
                    confirmationStatusInformationId,
                    journey,
                    status,
                    recurrenceType,
                    frequency,
                    collectionDates,
                    mandatory,
                    amountPolicy,
                    creditor,
                    payer,
                    debtor,
                    contractReference,
                    payerMunicipalityCode,
                    rejectionReason,
                    cancellationReason,
                    cancelerDocument,
                    recurrenceCreatedAt,
                    requestCreatedAt,
                    requestExpiresAt,
                    updatedAt,
                    authorizedAt,
                    canceledAt,
                    version
            );
            case EMPRESTIMO -> new EmprestimoAuthorization(
                    id,
                    requestId,
                    statusInformationId,
                    confirmationStatusInformationId,
                    journey,
                    status,
                    recurrenceType,
                    frequency,
                    collectionDates,
                    mandatory,
                    amountPolicy,
                    creditor,
                    payer,
                    debtor,
                    contractReference,
                    payerMunicipalityCode,
                    rejectionReason,
                    cancellationReason,
                    cancelerDocument,
                    recurrenceCreatedAt,
                    requestCreatedAt,
                    requestExpiresAt,
                    updatedAt,
                    authorizedAt,
                    canceledAt,
                    version
            );
        };
    }
}
