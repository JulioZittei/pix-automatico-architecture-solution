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
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;

import java.time.Duration;
import java.time.Instant;

public final class PixAutomaticoAuthorization extends Authorization {

    private static final Duration MAX_REQUEST_EXPIRATION_WINDOW = Duration.ofDays(30);

    public PixAutomaticoAuthorization(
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
        super(
                ProductType.PIX_AUTOMATICO,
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
    }

    public static PixAutomaticoAuthorization receiveRequest(
            RecurrenceId recurrenceId,
            RequestId requestId,
            Frequency frequency,
            CollectionDates collectionDates,
            boolean mandatory,
            AmountPolicy amountPolicy,
            Creditor creditor,
            Payer payer,
            Debtor debtor,
            ContractReference contractReference,
            Instant recurrenceCreatedAt,
            Instant requestCreatedAt,
            Instant requestExpiresAt
    ) {
        FieldValidations.requireNonNull(requestId, "requestId", RejectionReason.CH16);
        FieldValidations.requireNonNull(requestCreatedAt, "requestCreatedAt", RejectionReason.AP08);
        FieldValidations.requireNonNull(requestExpiresAt, "requestExpiresAt", RejectionReason.AP08);
        validateExpirationWindow(requestCreatedAt, requestExpiresAt);
        return new PixAutomaticoAuthorization(
                recurrenceId,
                requestId,
                null,
                null,
                JourneyType.JOURNEY_1,
                AuthorizationStatus.PENDING,
                RecurrenceType.RCUR,
                frequency,
                collectionDates,
                mandatory,
                amountPolicy,
                creditor,
                payer,
                debtor,
                contractReference,
                null,
                null,
                null,
                null,
                recurrenceCreatedAt,
                requestCreatedAt,
                requestExpiresAt,
                requestCreatedAt,
                null,
                null,
                null
        );
    }

    public static PixAutomaticoAuthorization scanQrCode(
            RecurrenceId recurrenceId,
            JourneyType journey,
            Frequency frequency,
            CollectionDates collectionDates,
            AmountPolicy amountPolicy,
            Creditor creditor,
            Payer payer,
            Debtor debtor,
            ContractReference contractReference,
            Instant recurrenceCreatedAt,
            Instant scannedAt
    ) {
        validateQrCodeJourney(journey);
        FieldValidations.requireNonNull(scannedAt, "scannedAt");
        FieldValidations.requireNonNull(payer, "payer", RejectionReason.AP01);
        Ispb payerIspb = FieldValidations.requireNonNull(payer.ispb(), "payer.ispb", RejectionReason.CH16);
        StatusInformationId generatedStatusId = StatusInformationId.generate(payerIspb, scannedAt);
        return new PixAutomaticoAuthorization(
                recurrenceId,
                null,
                generatedStatusId,
                null,
                journey,
                AuthorizationStatus.PENDING,
                RecurrenceType.RCUR,
                frequency,
                collectionDates,
                false,
                amountPolicy,
                creditor,
                payer,
                debtor,
                contractReference,
                null,
                null,
                null,
                null,
                recurrenceCreatedAt,
                scannedAt,
                null,
                scannedAt,
                null,
                null,
                null
        );
    }

    @Override
    public void refreshFromQrCode(
            JourneyType journey,
            Frequency frequency,
            CollectionDates collectionDates,
            AmountPolicy amountPolicy,
            Creditor creditor,
            Payer payer,
            Debtor debtor,
            ContractReference contractReference,
            Instant scannedAt
    ) {
        validateQrCodeJourney(journey);
        FieldValidations.requireNonNull(scannedAt, "scannedAt");
        this.state = this.state.refreshQrCode();
        FieldValidations.requireNonNull(payer, "payer", RejectionReason.AP01);
        Ispb payerIspb = FieldValidations.requireNonNull(payer.ispb(), "payer.ispb", RejectionReason.CH16);

        String originalSortKey = this.replacedSortKeyValue == null ? this.sortKeyValue() : this.replacedSortKeyValue;
        this.statusInformationId = generateDistinctStatusInformationId(payerIspb, scannedAt, originalSortKey);
        this.replacedSortKeyValue = originalSortKey;

        setJourney(journey);
        setFrequency(frequency);
        setCollectionDates(collectionDates);
        setAmountPolicy(amountPolicy);
        setCreditor(creditor);
        setPayer(payer);
        setDebtor(debtor);
        setContractReference(contractReference);
        setUpdatedAt(scannedAt);
    }

    @Override
    public void requestConfirmation(
            MunicipalityCode municipalityCode,
            JourneyType confirmationJourney,
            Instant requestedAt
    ) {
        FieldValidations.requireNonNull(confirmationJourney, "journey");
        FieldValidations.requireNonNull(requestedAt, "requestedAt");
        if (confirmationJourney != this.journey) {
            throw new DomainValidationException(
                    "Journey mismatch: expected " + this.journey + " but received " + confirmationJourney
            );
        }
        this.state = applyTransitionHandlingExpiration(
                () -> this.state.dispatchConfirmation(requestedAt, this.requestExpiresAt),
                requestedAt
        );
        this.payerMunicipalityCode = municipalityCode == null ? MunicipalityCode.UNKNOWN : municipalityCode;
        this.confirmationStatusInformationId = StatusInformationId.generate(this.payer.ispb(), requestedAt);
        this.updatedAt = requestedAt;
    }

    @Override
    public void confirmByReceiver(Instant confirmedAt) {
        FieldValidations.requireNonNull(confirmedAt, "confirmedAt");
        this.state = this.state.confirmByReceiver();
        this.authorizedAt = confirmedAt;
        this.updatedAt = confirmedAt;
    }

    @Override
    public void rejectByReceiver(RejectionReason reason, Instant rejectedAt) {
        FieldValidations.requireNonNull(reason, "rejectionReason");
        FieldValidations.requireNonNull(rejectedAt, "rejectedAt");
        this.state = this.state.rejectByReceiver();
        this.rejectionReason = reason;
        this.updatedAt = rejectedAt;
    }

    @Override
    public void reject(RejectionReason reason, JourneyType rejectionJourney, Instant rejectedAt) {
        FieldValidations.requireNonNull(reason, "rejectionReason");
        FieldValidations.requireNonNull(rejectionJourney, "journey");
        FieldValidations.requireNonNull(rejectedAt, "rejectedAt");
        if (rejectionJourney != JourneyType.JOURNEY_1) {
            throw new DomainValidationException("User rejection is only allowed for Journey 1");
        }
        if (rejectionJourney != this.journey) {
            throw new DomainValidationException(
                    "Journey mismatch: expected " + this.journey + " but received " + rejectionJourney
            );
        }
        if (!reason.isAllowedForUserRejection()) {
            throw new DomainValidationException("User rejection requires AP13 or AP14");
        }
        this.state = applyTransitionHandlingExpiration(
                () -> this.state.reject(rejectedAt, this.requestExpiresAt),
                rejectedAt
        );
        this.rejectionReason = reason;
        this.payerMunicipalityCode = null;
        this.updatedAt = rejectedAt;
    }

    @Override
    protected void setId(RecurrenceId id) {
        super.setId(id);
        if (!id.isBacenPixFormat()) {
            throw new DomainValidationException(
                    "recurrenceId must follow 29-char Bacen format for PIX_AUTOMATICO",
                    RejectionReason.CH16
            );
        }
    }

    @Override
    protected void setJourney(JourneyType journey) {
        this.journey = FieldValidations.requireNonNull(journey, "journey");
    }

    @Override
    protected void setCollectionDates(CollectionDates collectionDates) {
        this.collectionDates = FieldValidations.requireNonNull(
                collectionDates,
                "collectionDates",
                RejectionReason.AP08
        );
    }

    @Override
    protected void setMandatory(boolean mandatory) {
        if (mandatory) {
            throw new DomainValidationException("mandatory indicator must always be false", RejectionReason.CH16);
        }
        this.mandatory = false;
    }

    @Override
    protected void setAmountPolicy(AmountPolicy amountPolicy) {
        this.amountPolicy = amountPolicy == null ? new AmountPolicy(null, null) : amountPolicy;
    }

    @Override
    protected void setCreditor(Creditor creditor) {
        FieldValidations.requireNonNull(creditor, "creditor", RejectionReason.AP03);
        FieldValidations.requireNonNull(creditor.ispb(), "creditor.ispb", RejectionReason.CH16);
        this.creditor = creditor;
    }

    @Override
    protected void setPayer(Payer payer) {
        super.setPayer(payer);
        FieldValidations.requireNonNull(payer.ispb(), "payer.ispb", RejectionReason.CH16);
    }

    @Override
    protected void setContractReference(ContractReference contractReference) {
        FieldValidations.requireNonNull(contractReference, "contractReference");
        FieldValidations.requireNonBlank(contractReference.contractNumber(), "contractNumber");
        this.contractReference = contractReference;
    }

    private static StatusInformationId generateDistinctStatusInformationId(
            Ispb senderIspb,
            Instant timestamp,
            String previousValue
    ) {
        StatusInformationId candidate = StatusInformationId.generate(senderIspb, timestamp);
        while (candidate.value().equals(previousValue)) {
            candidate = StatusInformationId.generate(senderIspb, timestamp);
        }
        return candidate;
    }

    private static void validateExpirationWindow(Instant requestCreatedAt, Instant requestExpiresAt) {
        if (!requestExpiresAt.isAfter(requestCreatedAt)) {
            throw new DomainValidationException("requestExpiresAt must be after requestCreatedAt", RejectionReason.AP08);
        }
        if (Duration.between(requestCreatedAt, requestExpiresAt).compareTo(MAX_REQUEST_EXPIRATION_WINDOW) > 0) {
            throw new DomainValidationException("requestExpiresAt cannot exceed 30 days", RejectionReason.AP08);
        }
    }

    private static void validateQrCodeJourney(JourneyType journey) {
        FieldValidations.requireNonNull(journey, "journey");
        if (!journey.isQrCodeJourney()) {
            throw new DomainValidationException("QR Code flow requires journey 2, 3, or 4");
        }
    }
}
