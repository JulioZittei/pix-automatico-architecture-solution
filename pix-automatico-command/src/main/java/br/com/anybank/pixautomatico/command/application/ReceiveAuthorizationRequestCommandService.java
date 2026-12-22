package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationStateSnapshot;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.ReceiveAuthorizationRequestInput;
import br.com.anybank.pixautomatico.command.infrastructure.logging.LogMasker;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.MessageId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class ReceiveAuthorizationRequestCommandService {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final OutboundMessageFactory messageFactory;
    private final Clock clock;

    public CommandExecutionResult<AuthorizationCommandOutput> execute(ReceiveAuthorizationRequestInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(
                FieldValidations.requireNonBlank(input.requestId(), "requestId")
        );
        String rawRecurrenceId = FieldValidations.requireNonBlank(input.recurrenceId(), "recurrenceId");
        UUID recurrenceUuid = DeterministicUuid.fromRawKey(rawRecurrenceId);

        return unitOfWork.executeIdempotent(recurrenceUuid, idempotencyKey, input, () -> processRequest(input, recurrenceUuid));
    }

    private CommandOutcome processRequest(ReceiveAuthorizationRequestInput input, UUID recurrenceUuid) {
        Instant now = Instant.now(clock);
        try {
            new MessageId(input.messageId());
            new Ispb(input.senderIspb());
            RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
            RequestId requestId = new RequestId(input.requestId());
            RecurrenceType.fromCode(input.recurrenceType());

            List<Authorization> existingItems = authorizations.allOfRecurrenceId(recurrenceId);
            if (hasBlockingAuthorization(existingItems, requestId)) {
                return buildRejectionOutcome(input, recurrenceUuid, RejectionReason.AM05, now);
            }

            Authorization created = Authorization.receiveRequest(
                    recurrenceId,
                    requestId,
                    Frequency.fromCode(input.frequency()),
                    DomainInputTranslator.toCollectionDates(input.firstCollectionDate(), input.finalCollectionDate()),
                    Boolean.TRUE.equals(input.mandatory()),
                    DomainInputTranslator.toAmountPolicy(input.amount(), input.maximumAmountFloor()),
                    DomainInputTranslator.toCreditor(input.creditor()),
                    DomainInputTranslator.toPayer(input.payer()),
                    DomainInputTranslator.toDebtor(input.debtor()),
                    DomainInputTranslator.toContractReference(input.contractNumber(), input.description()),
                    input.recurrenceCreatedAt(),
                    input.requestCreatedAt(),
                    input.requestExpiresAt()
            );

            log.info("Accepted authorization request recurrenceId={} requestId={} payerDoc={} account={}",
                    created.id(), created.sortKeyValue(), LogMasker.maskDocument(created.payerDocumentValue()),
                    LogMasker.maskAccount(created.payerBranch(), created.payerAccountNumber()));

            String outboundJson = messageFactory.createRequestAcceptedJson(created, now);
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    created,
                    true,
                    MandateStatus.PDNG.name(),
                    null
            );
            return CommandOutcome.stateAndEventWithSiblings(
                    created,
                    existingItems,
                    "AUTHORIZATION_REQUEST_ACCEPTED",
                    created.id().value(),
                    output,
                    OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                    outboundJson,
                    now
            );
        } catch (DomainValidationException ex) {
            log.warn("Rejecting authorization request recurrenceId={} reason={} msg={}",
                    input.recurrenceId(), ex.rejectionReason(), ex.getMessage());
            return buildRejectionOutcome(input, recurrenceUuid, ex.rejectionReason(), now);
        }
    }

    private static boolean hasBlockingAuthorization(List<Authorization> existingItems, RequestId incomingRequestId) {
        return existingItems.stream().anyMatch(item ->
                item.isConfirmed()
                        || item.isConfirmationDispatched()
                        || (item.isJourney1() && item.isPending())
                        || item.sortKeyValue().equals(incomingRequestId.value())
        );
    }

    private CommandOutcome buildRejectionOutcome(
            ReceiveAuthorizationRequestInput input,
            UUID recurrenceUuid,
            RejectionReason reason,
            Instant now
    ) {
        String outboundJson = messageFactory.createRequestRejectedJson(input, reason, now);
        AuthorizationCommandOutput output = AuthorizationCommandOutput.rejectedWithoutState(
                input.recurrenceId(),
                recurrenceUuid,
                input.requestId(),
                reason.name(),
                now
        );
        AuthorizationStateSnapshot stateSnapshot = AuthorizationStateSnapshot.fromRejectedRequest(
                input,
                recurrenceUuid,
                reason,
                now
        );
        return CommandOutcome.eventOnlyWithSnapshot(
                stateSnapshot,
                "AUTHORIZATION_REQUEST_REJECTED",
                input.recurrenceId(),
                output,
                OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                outboundJson,
                now
        );
    }
}
