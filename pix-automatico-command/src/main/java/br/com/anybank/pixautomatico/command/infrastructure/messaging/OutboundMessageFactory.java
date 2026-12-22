package br.com.anybank.pixautomatico.command.infrastructure.messaging;

import br.com.anybank.pixautomatico.command.application.dto.CancelerData;
import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.command.application.dto.DebtorData;
import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import br.com.anybank.pixautomatico.command.application.dto.ReceiveAuthorizationRequestInput;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationId;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.MessageId;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

@RequiredArgsConstructor
public class OutboundMessageFactory {

    private static final Ispb DEFAULT_PSP_ISPB = new Ispb("11111111");

    private final JsonMapper jsonMapper;

    public String createRequestAcceptedJson(Authorization authorization, Instant now) {
        Ispb sender = authorization.payer().ispb();
        AuthorizationResponseMessage message = baseAcceptedBuilder(authorization, sender, now)
                .originalMessageReferenceId(authorization.solicitationRequestIdValue())
                .mandateStatus(MandateStatus.PDNG.name())
                .build();
        return jsonMapper.writeValueAsString(message);
    }

    public String createUserConfirmedJson(Authorization authorization, Instant now) {
        Ispb sender = authorization.payer().ispb();
        String statusInfoId = authorization.confirmationStatusInformationIdValue() != null
                ? authorization.confirmationStatusInformationIdValue()
                : StatusInformationId.generate(sender, now).value();
        AuthorizationResponseMessage message = baseAcceptedBuilder(authorization, sender, now)
                .statusInformationId(statusInfoId)
                .originalMessageReferenceId(authorization.solicitationRequestIdValue())
                .mandateStatus(MandateStatus.CFDB.name())
                .journey(authorization.journey().number())
                .payerMunicipalityCode(authorization.payerMunicipalityCodeValue())
                .authorizedAt(authorization.authorizedAt())
                .build();
        return jsonMapper.writeValueAsString(message);
    }

    public String createUserRejectedJson(Authorization authorization, RejectionReason reason, Instant now) {
        Ispb sender = authorization.payer().ispb();
        AuthorizationResponseMessage message = AuthorizationResponseMessage.builder()
                .messageId(MessageId.generate(sender).value())
                .senderIspb(sender.value())
                .createdAt(now)
                .statusInformationId(StatusInformationId.generate(sender, now).value())
                .originalMessageReferenceId(authorization.solicitationRequestIdValue())
                .recurrenceId(authorization.id().value())
                .accepted(false)
                .rejectionReason(reason.name())
                .recurrenceType(authorization.recurrenceType().name())
                .frequency(authorization.frequency().name())
                .firstCollectionDate(authorization.firstCollectionDate())
                .finalCollectionDate(authorization.finalCollectionDate())
                .mandatory(authorization.mandatory())
                .amount(authorization.fixedAmountValue())
                .maximumAmountFloor(authorization.maximumAmountFloorValue())
                .creditor(toCreditorData(authorization))
                .payer(toPayerData(authorization))
                .debtor(toDebtorData(authorization))
                .contractNumber(authorization.contractNumber())
                .description(authorization.description())
                .build();
        return jsonMapper.writeValueAsString(message);
    }

    public String createRequestRejectedJson(ReceiveAuthorizationRequestInput input, RejectionReason reason, Instant now) {
        Ispb sender = resolveSenderIspb(input.payer());
        AuthorizationResponseMessage message = AuthorizationResponseMessage.builder()
                .messageId(MessageId.generate(sender).value())
                .senderIspb(sender.value())
                .createdAt(now)
                .statusInformationId(StatusInformationId.generate(sender, now).value())
                .originalMessageReferenceId(input.requestId())
                .recurrenceId(input.recurrenceId())
                .accepted(false)
                .rejectionReason(reason.name())
                .recurrenceType(input.recurrenceType())
                .frequency(input.frequency())
                .firstCollectionDate(input.firstCollectionDate())
                .finalCollectionDate(input.finalCollectionDate())
                .mandatory(input.mandatory())
                .amount(input.amount())
                .maximumAmountFloor(input.maximumAmountFloor())
                .creditor(input.creditor())
                .payer(input.payer())
                .debtor(input.debtor())
                .contractNumber(input.contractNumber())
                .description(input.description())
                .build();
        return jsonMapper.writeValueAsString(message);
    }

    public String createPayerCancellationJson(Authorization authorization, Instant now) {
        Ispb sender = authorization.payer().ispb();
        AuthorizationCancellationMessage message = AuthorizationCancellationMessage.builder()
                .messageId(MessageId.generate(sender).value())
                .senderIspb(sender.value())
                .createdAt(now)
                .cancellationId(CancellationId.generate(sender, now).value())
                .recurrenceId(authorization.id().value())
                .cancellationReason(authorization.cancellationReason().name())
                .canceler(new CancelerData(authorization.cancelerDocumentValue()))
                .cancelerDocument(authorization.cancelerDocumentValue())
                .recurrenceType(authorization.recurrenceType().name())
                .frequency(authorization.frequency().name())
                .firstCollectionDate(authorization.firstCollectionDate())
                .finalCollectionDate(authorization.finalCollectionDate())
                .mandatory(authorization.mandatory())
                .amount(authorization.fixedAmountValue())
                .creditor(toCreditorData(authorization))
                .payer(toPayerData(authorization))
                .debtor(toDebtorData(authorization))
                .contractNumber(authorization.contractNumber())
                .description(authorization.description())
                .recurrenceCreatedAt(authorization.recurrenceCreatedAt())
                .canceledAt(authorization.canceledAt())
                .build();
        return jsonMapper.writeValueAsString(message);
    }

    public String createReceiverCancellationAcceptedJson(
            Authorization authorization,
            String originalCancellationId,
            Instant now
    ) {
        Ispb sender = authorization.payer().ispb();
        AuthorizationResponseMessage message = baseAcceptedBuilder(authorization, sender, now)
                .originalMessageReferenceId(originalCancellationId)
                .mandateStatus(MandateStatus.CCLD.name())
                .build();
        return jsonMapper.writeValueAsString(message);
    }

    public String createReceiverCancellationRejectedJson(
            String recurrenceId,
            String originalCancellationId,
            RejectionReason reason,
            Instant now
    ) {
        AuthorizationResponseMessage message = AuthorizationResponseMessage.builder()
                .messageId(MessageId.generate(DEFAULT_PSP_ISPB).value())
                .senderIspb(DEFAULT_PSP_ISPB.value())
                .createdAt(now)
                .statusInformationId(StatusInformationId.generate(DEFAULT_PSP_ISPB, now).value())
                .originalMessageReferenceId(originalCancellationId)
                .recurrenceId(recurrenceId)
                .accepted(false)
                .rejectionReason(reason.name())
                .build();
        return jsonMapper.writeValueAsString(message);
    }

    private AuthorizationResponseMessage.AuthorizationResponseMessageBuilder baseAcceptedBuilder(
            Authorization authorization,
            Ispb sender,
            Instant now
    ) {
        return AuthorizationResponseMessage.builder()
                .messageId(MessageId.generate(sender).value())
                .senderIspb(sender.value())
                .createdAt(now)
                .statusInformationId(StatusInformationId.generate(sender, now).value())
                .recurrenceId(authorization.id().value())
                .accepted(true)
                .recurrenceType(authorization.recurrenceType().name())
                .frequency(authorization.frequency().name())
                .firstCollectionDate(authorization.firstCollectionDate())
                .finalCollectionDate(authorization.finalCollectionDate())
                .mandatory(authorization.mandatory())
                .amount(authorization.fixedAmountValue())
                .maximumAmountFloor(authorization.maximumAmountFloorValue())
                .creditor(toCreditorData(authorization))
                .payer(toPayerData(authorization))
                .debtor(toDebtorData(authorization))
                .contractNumber(authorization.contractNumber())
                .description(authorization.description())
                .recurrenceCreatedAt(authorization.recurrenceCreatedAt())
                .updatedAt(authorization.updatedAt());
    }

    private static Ispb resolveSenderIspb(PayerData payer) {
        if (payer == null || payer.ispb() == null || !payer.ispb().matches("^[0-9A-Z]{8}$")) {
            return DEFAULT_PSP_ISPB;
        }
        return new Ispb(payer.ispb());
    }

    private static CreditorData toCreditorData(Authorization authorization) {
        return new CreditorData(
                authorization.creditorName(),
                authorization.creditorDocumentValue(),
                authorization.creditorIspbValue()
        );
    }

    private static PayerData toPayerData(Authorization authorization) {
        return new PayerData(
                authorization.payerDocumentValue(),
                authorization.payerBranch(),
                authorization.payerAccountNumber(),
                authorization.payerIspbValue()
        );
    }

    private static DebtorData toDebtorData(Authorization authorization) {
        if (authorization.debtor() == null) {
            return null;
        }
        return new DebtorData(authorization.debtorName(), authorization.debtorDocumentValue());
    }
}
