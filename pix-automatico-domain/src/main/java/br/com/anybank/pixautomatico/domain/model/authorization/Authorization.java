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
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public sealed abstract class Authorization implements AggregateRoot<RecurrenceId>
        permits PixAutomaticoAuthorization, DdaAuthorization, SeguroAuthorization, EmprestimoAuthorization {

    protected static final Ispb DEFAULT_INTERNAL_ISPB = new Ispb("11111111");

    protected ProductType productType;
    protected RecurrenceId id;
    protected RequestId requestId;
    protected StatusInformationId statusInformationId;
    protected StatusInformationId confirmationStatusInformationId;
    protected String replacedSortKeyValue;
    protected JourneyType journey;
    protected AuthorizationState state;
    protected RecurrenceType recurrenceType;
    protected Frequency frequency;
    protected CollectionDates collectionDates;
    protected boolean mandatory;
    protected AmountPolicy amountPolicy;
    protected Creditor creditor;
    protected Payer payer;
    protected Debtor debtor;
    protected ContractReference contractReference;
    protected MunicipalityCode payerMunicipalityCode;
    protected RejectionReason rejectionReason;
    protected CancellationReason cancellationReason;
    protected Document cancelerDocument;
    protected Instant recurrenceCreatedAt;
    protected Instant requestCreatedAt;
    protected Instant requestExpiresAt;
    protected Instant updatedAt;
    protected Instant authorizedAt;
    protected Instant canceledAt;
    protected Long version;

    protected Authorization(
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
        setProductType(productType);
        setId(id);
        setSortKeyIdentifiers(requestId, statusInformationId);
        this.confirmationStatusInformationId = confirmationStatusInformationId;
        setJourney(journey);
        setStatus(status);
        setRecurrenceType(recurrenceType == null ? RecurrenceType.RCUR : recurrenceType);
        setFrequency(frequency);
        setCollectionDates(collectionDates);
        setMandatory(mandatory);
        setAmountPolicy(amountPolicy);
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

    @Builder(builderClassName = "ExistingAuthorizationBuilder", builderMethodName = "existing")
    private static Authorization reconstitute(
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
        return AuthorizationFactory.reconstitute(
                productType,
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
        return PixAutomaticoAuthorization.receiveRequest(
                recurrenceId,
                requestId,
                frequency,
                collectionDates,
                mandatory,
                amountPolicy,
                creditor,
                payer,
                debtor,
                contractReference,
                recurrenceCreatedAt,
                requestCreatedAt,
                requestExpiresAt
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
        return PixAutomaticoAuthorization.scanQrCode(
                recurrenceId,
                journey,
                frequency,
                collectionDates,
                amountPolicy,
                creditor,
                payer,
                debtor,
                contractReference,
                recurrenceCreatedAt,
                scannedAt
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
        throw new AuthorizationConflictException(
                "QR Code refresh is not supported for product " + this.productType
        );
    }

    public void requestConfirmation(
            MunicipalityCode municipalityCode,
            JourneyType confirmationJourney,
            Instant requestedAt
    ) {
        throw new AuthorizationConflictException(
                "Manual confirmation is not required for product " + this.productType
        );
    }

    public void confirmByReceiver(Instant confirmedAt) {
        throw new AuthorizationConflictException(
                "Receiver confirmation is not supported for product " + this.productType
        );
    }

    public void rejectByReceiver(RejectionReason reason, Instant rejectedAt) {
        throw new AuthorizationConflictException(
                "Receiver rejection is not supported for product " + this.productType
        );
    }

    public void reject(RejectionReason reason, JourneyType rejectionJourney, Instant rejectedAt) {
        throw new AuthorizationConflictException(
                "User rejection is not supported for product " + this.productType
        );
    }

    public void cancelByPayer(CancellationReason reason, Document cancelerDoc, Instant canceledAt) {
        FieldValidations.requireNonNull(reason, "cancellationReason");
        FieldValidations.requireNonNull(cancelerDoc, "cancelerDocument");
        FieldValidations.requireNonNull(canceledAt, "canceledAt");
        if (!reason.isAllowedForPayer()) {
            throw new DomainValidationException("Cancellation reason " + reason + " is not allowed for payer");
        }
        this.state = this.state.cancel();
        applyCancellation(reason, cancelerDoc, canceledAt);
    }

    public void cancelByReceiver(CancellationReason reason, Document cancelerDoc, Instant canceledAt) {
        FieldValidations.requireNonNull(reason, "cancellationReason", RejectionReason.AP10);
        FieldValidations.requireNonNull(cancelerDoc, "cancelerDocument", RejectionReason.AP10);
        FieldValidations.requireNonNull(canceledAt, "canceledAt", RejectionReason.AP10);
        this.state = this.state.cancel();
        applyCancellation(reason, cancelerDoc, canceledAt);
    }

    public void expire(Instant currentTime) {
        FieldValidations.requireNonNull(currentTime, "currentTime");
        this.state = this.state.expire(currentTime, this.requestExpiresAt);
        this.updatedAt = currentTime;
    }

    protected void applyCancellation(CancellationReason reason, Document cancelerDoc, Instant timestamp) {
        this.cancellationReason = reason;
        this.cancelerDocument = cancelerDoc;
        this.canceledAt = timestamp;
        this.updatedAt = timestamp;
    }

    protected AuthorizationState applyTransitionHandlingExpiration(
            Supplier<AuthorizationState> transition,
            Instant currentTime
    ) {
        try {
            return transition.get();
        } catch (AuthorizationConflictException ex) {
            if (ex.rejectionReason() == RejectionReason.AP08) {
                this.state = ExpiredState.INSTANCE;
                this.updatedAt = currentTime;
            }
            throw ex;
        }
    }

    protected static StatusInformationId generateInternalStatusId(Payer payer, Instant timestamp) {
        Ispb sender = (payer != null && payer.ispb() != null) ? payer.ispb() : DEFAULT_INTERNAL_ISPB;
        return StatusInformationId.generate(sender, timestamp);
    }

    protected void setProductType(ProductType productType) {
        this.productType = productType == null ? ProductType.PIX_AUTOMATICO : productType;
    }

    protected void setId(RecurrenceId id) {
        this.id = FieldValidations.requireNonNull(id, "recurrenceId");
    }

    protected void setSortKeyIdentifiers(RequestId requestId, StatusInformationId statusInformationId) {
        if (requestId == null && statusInformationId == null) {
            throw new DomainValidationException(
                    "Either requestId (SC...) or statusInformationId (IS...) must be present",
                    RejectionReason.CH16
            );
        }
        if (requestId != null && statusInformationId != null) {
            throw new DomainValidationException(
                    "requestId and statusInformationId are mutually exclusive",
                    RejectionReason.CH16
            );
        }
        this.requestId = requestId;
        this.statusInformationId = statusInformationId;
    }

    protected abstract void setJourney(JourneyType journey);

    protected void setStatus(AuthorizationStatus status) {
        this.state = AuthorizationState.of(status, this.confirmationStatusInformationId);
    }

    protected void setRecurrenceType(RecurrenceType recurrenceType) {
        this.recurrenceType = FieldValidations.requireNonNull(recurrenceType, "recurrenceType");
    }

    protected void setFrequency(Frequency frequency) {
        this.frequency = FieldValidations.requireNonNull(frequency, "frequency");
    }

    protected abstract void setCollectionDates(CollectionDates collectionDates);

    protected abstract void setMandatory(boolean mandatory);

    protected abstract void setAmountPolicy(AmountPolicy amountPolicy);

    protected abstract void setCreditor(Creditor creditor);

    protected void setPayer(Payer payer) {
        this.payer = FieldValidations.requireNonNull(payer, "payer", RejectionReason.AP01);
    }

    protected void setDebtor(Debtor debtor) {
        if (debtor != null && debtor.document().equals(this.payer.document())) {
            throw new DomainValidationException(
                    "debtor document must differ from payer document when informed",
                    RejectionReason.CH16
            );
        }
        this.debtor = debtor;
    }

    protected abstract void setContractReference(ContractReference contractReference);

    protected void setRecurrenceCreatedAt(Instant recurrenceCreatedAt) {
        this.recurrenceCreatedAt = FieldValidations.requireNonNull(
                recurrenceCreatedAt,
                "recurrenceCreatedAt",
                RejectionReason.AP08
        );
    }

    protected void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = FieldValidations.requireNonNull(updatedAt, "updatedAt");
    }

    public ProductType productType() {
        return productType;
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

    public StatusInformationId statusInformationId() {
        return statusInformationId;
    }

    public StatusInformationId confirmationStatusInformationId() {
        return confirmationStatusInformationId;
    }

    public String confirmationStatusInformationIdValue() {
        return Optional.ofNullable(confirmationStatusInformationId).map(StatusInformationId::value).orElse(null);
    }

    public boolean isConfirmationDispatched() {
        return state.isConfirmationDispatched();
    }

    public String solicitationRequestIdValue() {
        return Optional.ofNullable(requestId).map(RequestId::value).orElse(null);
    }

    public String sortKeyValue() {
        if (requestId != null) {
            return requestId.value();
        }
        return statusInformationId.value();
    }

    public String requestIdValue() {
        return sortKeyValue();
    }

    public String replacedSortKeyValue() {
        return replacedSortKeyValue;
    }

    public JourneyType journey() {
        return journey;
    }

    public boolean isJourney1() {
        return journey == JourneyType.JOURNEY_1;
    }

    public boolean isQrCodeJourney() {
        return journey != null && journey.isQrCodeJourney();
    }

    public AuthorizationStatus status() {
        return state.status();
    }

    public boolean isPending() {
        return state.isPending();
    }

    public boolean isConfirmed() {
        return state.isConfirmed();
    }

    public boolean isActive() {
        return state.isActive();
    }

    public boolean isCanceled() {
        return state.isCanceled();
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
        return Optional.ofNullable(contractReference).map(ContractReference::contractNumber).orElse(null);
    }

    public String description() {
        return Optional.ofNullable(contractReference).map(ContractReference::description).orElse(null);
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
        return Objects.equals(this.id, that.id)
                && Objects.equals(this.sortKeyValue(), that.sortKeyValue());
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id, this.sortKeyValue());
    }
}
