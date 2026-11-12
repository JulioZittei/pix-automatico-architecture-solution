package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AggregateRoot;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class Authorization implements AggregateRoot<RecurrenceId> {

    private static final Duration MAX_REQUEST_EXPIRATION_WINDOW = Duration.ofDays(30);

    private RecurrenceId id;
    private RequestId requestId;
    private JourneyType journey;
    private AuthorizationStatus status;
    private RecurrenceType recurrenceType;
    private Frequency frequency;
    private CollectionDates collectionDates;
    private boolean mandatory;
    private AmountPolicy amountPolicy;
    private Creditor creditor;
    private Payer payer;
    private Debtor debtor;
    private ContractReference contractReference;
    private MunicipalityCode payerMunicipalityCode;
    private RejectionReason rejectionReason;
    private CancellationReason cancellationReason;
    private Document cancelerDocument;
    private Instant recurrenceCreatedAt;
    private Instant requestCreatedAt;
    private Instant requestExpiresAt;
    private Instant updatedAt;
    private Instant authorizedAt;
    private Instant canceledAt;
    private Long version;

    @Builder(builderClassName = "ExistingAuthorizationBuilder", builderMethodName = "existing")
    private Authorization(
            RecurrenceId id,
            RequestId requestId,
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
        setId(id);
        setRequestId(requestId);
        setJourney(journey);
        setStatus(status);
        setRecurrenceType(recurrenceType == null ? RecurrenceType.RCUR : recurrenceType);
        setFrequency(frequency);
        setCollectionDates(collectionDates);
        setMandatory(mandatory);
        setAmountPolicy(amountPolicy == null ? new AmountPolicy(null, null) : amountPolicy);
        setCreditor(creditor);
        setPayer(payer);
        setDebtor(debtor);
        setContractReference(contractReference);
        this.payerMunicipalityCode = payerMunicipalityCode;
        this.rejectionReason = rejectionReason;
        this.cancellationReason = cancellationReason;
        this.cancelerDocument = cancelerDocument;
        setRecurrenceCreatedAt(recurrenceCreatedAt);
        this.requestCreatedAt = requestCreatedAt;
        this.requestExpiresAt = requestExpiresAt;
        setUpdatedAt(updatedAt);
        this.authorizedAt = authorizedAt;
        this.canceledAt = canceledAt;
        this.version = version;
    }

    public static Authorization receiveRequest(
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
        return new Authorization(
                recurrenceId,
                requestId,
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

    public static Authorization scanQrCode(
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
        return new Authorization(
                recurrenceId,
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
        if (this.status != AuthorizationStatus.PENDING) {
            throw new AuthorizationConflictException(
                    "Cannot refresh QR Code for authorization in status " + this.status
            );
        }
        setJourney(journey);
        setFrequency(frequency);
        setCollectionDates(collectionDates);
        setAmountPolicy(amountPolicy == null ? new AmountPolicy(null, null) : amountPolicy);
        setCreditor(creditor);
        setPayer(payer);
        setDebtor(debtor);
        setContractReference(contractReference);
        setUpdatedAt(scannedAt);
    }

    public void requestConfirmation(MunicipalityCode municipalityCode, JourneyType confirmationJourney, Instant requestedAt) {
        FieldValidations.requireNonNull(confirmationJourney, "journey");
        FieldValidations.requireNonNull(requestedAt, "requestedAt");
        verifyPendingAndNotExpired(requestedAt);
        if (confirmationJourney != this.journey) {
            throw new DomainValidationException(
                    "Journey mismatch: expected " + this.journey + " but received " + confirmationJourney
            );
        }
        this.payerMunicipalityCode = municipalityCode == null ? MunicipalityCode.UNKNOWN : municipalityCode;
        this.updatedAt = requestedAt;
    }

    public void confirmByReceiver(Instant confirmedAt) {
        FieldValidations.requireNonNull(confirmedAt, "confirmedAt");
        if (this.status != AuthorizationStatus.PENDING) {
            throw new AuthorizationConflictException(
                    "Cannot confirm authorization by receiver in status " + this.status
            );
        }
        this.status = AuthorizationStatus.CONFIRMED;
        this.authorizedAt = confirmedAt;
        this.updatedAt = confirmedAt;
    }

    public void rejectByReceiver(RejectionReason reason, Instant rejectedAt) {
        FieldValidations.requireNonNull(reason, "rejectionReason");
        FieldValidations.requireNonNull(rejectedAt, "rejectedAt");
        if (this.status != AuthorizationStatus.PENDING) {
            throw new AuthorizationConflictException(
                    "Cannot reject authorization by receiver in status " + this.status
            );
        }
        this.status = AuthorizationStatus.REJECTED;
        this.rejectionReason = reason;
        this.updatedAt = rejectedAt;
    }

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
        verifyPendingAndNotExpired(rejectedAt);
        this.status = AuthorizationStatus.REJECTED;
        this.rejectionReason = reason;
        this.payerMunicipalityCode = null;
        this.updatedAt = rejectedAt;
    }

    public void cancelByPayer(CancellationReason reason, Document cancelerDoc, Instant canceledAt) {
        FieldValidations.requireNonNull(reason, "cancellationReason");
        FieldValidations.requireNonNull(cancelerDoc, "cancelerDocument");
        FieldValidations.requireNonNull(canceledAt, "canceledAt");
        if (!reason.isAllowedForPayer()) {
            throw new DomainValidationException("Cancellation reason " + reason + " is not allowed for payer");
        }
        verifyCanBeCanceled();
        applyCancellation(reason, cancelerDoc, canceledAt);
    }

    public void cancelByReceiver(CancellationReason reason, Document cancelerDoc, Instant canceledAt) {
        FieldValidations.requireNonNull(reason, "cancellationReason", RejectionReason.AP10);
        FieldValidations.requireNonNull(cancelerDoc, "cancelerDocument", RejectionReason.AP10);
        FieldValidations.requireNonNull(canceledAt, "canceledAt", RejectionReason.AP10);
        verifyCanBeCanceled();
        applyCancellation(reason, cancelerDoc, canceledAt);
    }

    public void expire(Instant currentTime) {
        FieldValidations.requireNonNull(currentTime, "currentTime");
        if (this.status != AuthorizationStatus.PENDING) {
            throw new AuthorizationConflictException("Only PENDING authorizations can expire");
        }
        if (this.requestExpiresAt != null && currentTime.isBefore(this.requestExpiresAt)) {
            throw new DomainValidationException("Authorization has not reached requestExpiresAt yet");
        }
        this.status = AuthorizationStatus.EXPIRED;
        this.updatedAt = currentTime;
    }

    private void applyCancellation(CancellationReason reason, Document cancelerDoc, Instant timestamp) {
        this.status = AuthorizationStatus.CANCELED;
        this.cancellationReason = reason;
        this.cancelerDocument = cancelerDoc;
        this.canceledAt = timestamp;
        this.updatedAt = timestamp;
    }

    private void verifyPendingAndNotExpired(Instant currentTime) {
        if (this.status == AuthorizationStatus.PENDING
                && this.requestExpiresAt != null
                && !currentTime.isBefore(this.requestExpiresAt)) {
            this.status = AuthorizationStatus.EXPIRED;
            this.updatedAt = currentTime;
            throw new AuthorizationConflictException("Authorization request has expired", RejectionReason.AP08);
        }
        if (this.status != AuthorizationStatus.PENDING) {
            throw new AuthorizationConflictException("Authorization is not PENDING (current: " + this.status + ")");
        }
    }

    private void verifyCanBeCanceled() {
        if (!this.status.canCancel()) {
            throw new AuthorizationConflictException(
                    "Authorization cannot be canceled from status " + this.status,
                    RejectionReason.AP02
            );
        }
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

    private void setId(RecurrenceId id) {
        this.id = FieldValidations.requireNonNull(id, "recurrenceId");
    }

    private void setRequestId(RequestId requestId) {
        this.requestId = requestId;
    }

    private void setJourney(JourneyType journey) {
        this.journey = FieldValidations.requireNonNull(journey, "journey");
    }

    private void setStatus(AuthorizationStatus status) {
        this.status = FieldValidations.requireNonNull(status, "status");
    }

    private void setRecurrenceType(RecurrenceType recurrenceType) {
        this.recurrenceType = FieldValidations.requireNonNull(recurrenceType, "recurrenceType");
    }

    private void setFrequency(Frequency frequency) {
        this.frequency = FieldValidations.requireNonNull(frequency, "frequency");
    }

    private void setCollectionDates(CollectionDates collectionDates) {
        this.collectionDates = FieldValidations.requireNonNull(collectionDates, "collectionDates", RejectionReason.AP08);
    }

    private void setMandatory(boolean mandatory) {
        if (mandatory) {
            throw new DomainValidationException("mandatory indicator must always be false", RejectionReason.CH16);
        }
        this.mandatory = false;
    }

    private void setAmountPolicy(AmountPolicy amountPolicy) {
        this.amountPolicy = FieldValidations.requireNonNull(amountPolicy, "amountPolicy");
    }

    private void setCreditor(Creditor creditor) {
        this.creditor = FieldValidations.requireNonNull(creditor, "creditor", RejectionReason.AP03);
    }

    private void setPayer(Payer payer) {
        this.payer = FieldValidations.requireNonNull(payer, "payer", RejectionReason.AP01);
    }

    private void setDebtor(Debtor debtor) {
        if (debtor != null && debtor.document().equals(this.payer.document())) {
            throw new DomainValidationException(
                    "debtor document must differ from payer document when informed",
                    RejectionReason.CH16
            );
        }
        this.debtor = debtor;
    }

    private void setContractReference(ContractReference contractReference) {
        this.contractReference = FieldValidations.requireNonNull(contractReference, "contractReference");
    }

    private void setRecurrenceCreatedAt(Instant recurrenceCreatedAt) {
        this.recurrenceCreatedAt = FieldValidations.requireNonNull(recurrenceCreatedAt, "recurrenceCreatedAt", RejectionReason.AP08);
    }

    private void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = FieldValidations.requireNonNull(updatedAt, "updatedAt");
    }

    @Override
    public RecurrenceId id() {
        return id;
    }

    public UUID recurrenceUuid() {
        return DeterministicUuid.fromRecurrenceId(id);
    }

    public UUID accountUuid() {
        return payer.accountUuid();
    }

    public RequestId requestId() {
        return requestId;
    }

    public String requestIdValue() {
        return Optional.ofNullable(requestId).map(RequestId::value).orElse(null);
    }

    public JourneyType journey() {
        return journey;
    }

    public AuthorizationStatus status() {
        return status;
    }

    public boolean isPending() {
        return status == AuthorizationStatus.PENDING;
    }

    public boolean isActive() {
        return status.isActive();
    }

    public boolean isCanceled() {
        return status == AuthorizationStatus.CANCELED;
    }

    public RecurrenceType recurrenceType() {
        return recurrenceType;
    }

    public Frequency frequency() {
        return frequency;
    }

    public CollectionDates collectionDates() {
        return collectionDates;
    }

    public LocalDate firstCollectionDate() {
        return collectionDates.firstCollectionDate();
    }

    public LocalDate finalCollectionDate() {
        return collectionDates.finalCollectionDate();
    }

    public boolean mandatory() {
        return mandatory;
    }

    public AmountPolicy amountPolicy() {
        return amountPolicy;
    }

    public BigDecimal fixedAmountValue() {
        return amountPolicy.fixedAmountValue();
    }

    public BigDecimal maximumAmountFloorValue() {
        return amountPolicy.maximumAmountFloorValue();
    }

    public Creditor creditor() {
        return creditor;
    }

    public String creditorName() {
        return creditor.name();
    }

    public String creditorDocumentValue() {
        return creditor.documentValue();
    }

    public String creditorIspbValue() {
        return creditor.ispbValue();
    }

    public Payer payer() {
        return payer;
    }

    public String payerDocumentValue() {
        return payer.documentValue();
    }

    public String payerBranch() {
        return payer.branch();
    }

    public String payerAccountNumber() {
        return payer.accountNumber();
    }

    public String payerIspbValue() {
        return payer.ispbValue();
    }

    public Debtor debtor() {
        return debtor;
    }

    public String debtorName() {
        return Optional.ofNullable(debtor).map(Debtor::name).orElse(null);
    }

    public String debtorDocumentValue() {
        return Optional.ofNullable(debtor).map(Debtor::documentValue).orElse(null);
    }

    public ContractReference contractReference() {
        return contractReference;
    }

    public String contractNumber() {
        return contractReference.contractNumber();
    }

    public String description() {
        return contractReference.description();
    }

    public MunicipalityCode payerMunicipalityCode() {
        return payerMunicipalityCode;
    }

    public String payerMunicipalityCodeValue() {
        return Optional.ofNullable(payerMunicipalityCode).map(MunicipalityCode::value).orElse(null);
    }

    public RejectionReason rejectionReason() {
        return rejectionReason;
    }

    public CancellationReason cancellationReason() {
        return cancellationReason;
    }

    public Document cancelerDocument() {
        return cancelerDocument;
    }

    public String cancelerDocumentValue() {
        return Optional.ofNullable(cancelerDocument).map(Document::value).orElse(null);
    }

    public Instant recurrenceCreatedAt() {
        return recurrenceCreatedAt;
    }

    public Instant requestCreatedAt() {
        return requestCreatedAt;
    }

    public Instant requestExpiresAt() {
        return requestExpiresAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public Instant authorizedAt() {
        return authorizedAt;
    }

    public Instant canceledAt() {
        return canceledAt;
    }

    public Long version() {
        return version;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Authorization that)) {
            return false;
        }
        return Objects.equals(this.id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id);
    }
}
