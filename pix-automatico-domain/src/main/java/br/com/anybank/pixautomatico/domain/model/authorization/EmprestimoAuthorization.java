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

public final class EmprestimoAuthorization extends Authorization {

    public EmprestimoAuthorization(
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
                ProductType.EMPRESTIMO,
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

    public static EmprestimoAuthorization approveLoanInstallmentConsent(
            RecurrenceId recurrenceId,
            Frequency frequency,
            CollectionDates collectionDates,
            AmountPolicy amountPolicy,
            Creditor creditor,
            Payer payer,
            Debtor debtor,
            ContractReference contractReference,
            Instant recurrenceCreatedAt,
            Instant approvedAt
    ) {
        FieldValidations.requireNonNull(approvedAt, "approvedAt");
        StatusInformationId generatedStatusId = generateInternalStatusId(payer, approvedAt);
        return new EmprestimoAuthorization(
                recurrenceId,
                null,
                generatedStatusId,
                null,
                null,
                AuthorizationStatus.CONFIRMED,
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
                recurrenceCreatedAt == null ? approvedAt : recurrenceCreatedAt,
                approvedAt,
                null,
                approvedAt,
                approvedAt,
                null,
                null
        );
    }

    public void renegotiateInstallments(
            CollectionDates newCollectionDates,
            AmountPolicy newAmountPolicy,
            Instant renegotiatedAt
    ) {
        FieldValidations.requireNonNull(renegotiatedAt, "renegotiatedAt");
        setCollectionDates(newCollectionDates);
        setAmountPolicy(newAmountPolicy);
        setUpdatedAt(renegotiatedAt);
    }

    @Override
    protected void setJourney(JourneyType journey) {
        this.journey = journey;
    }

    @Override
    protected void setCollectionDates(CollectionDates collectionDates) {
        FieldValidations.requireNonNull(collectionDates, "collectionDates");
        FieldValidations.requireNonNull(collectionDates.finalCollectionDate(), "finalCollectionDate");
        this.collectionDates = collectionDates;
    }

    @Override
    protected void setMandatory(boolean mandatory) {
        this.mandatory = mandatory;
    }

    @Override
    protected void setAmountPolicy(AmountPolicy amountPolicy) {
        FieldValidations.requireNonNull(amountPolicy, "amountPolicy");
        if (!amountPolicy.hasFixedAmount()) {
            throw new DomainValidationException("fixedAmount is required for EMPRESTIMO");
        }
        this.amountPolicy = amountPolicy;
    }

    @Override
    protected void setCreditor(Creditor creditor) {
        this.creditor = FieldValidations.requireNonNull(creditor, "creditor");
    }

    @Override
    protected void setContractReference(ContractReference contractReference) {
        FieldValidations.requireNonNull(contractReference, "contractReference");
        FieldValidations.requireNonBlank(contractReference.contractNumber(), "contractNumber");
        this.contractReference = contractReference;
    }
}
