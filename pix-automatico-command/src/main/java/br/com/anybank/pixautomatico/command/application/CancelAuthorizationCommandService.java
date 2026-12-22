package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationStateSnapshot;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByPayerInput;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByReceiverInput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationId;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.MessageId;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class CancelAuthorizationCommandService implements CancelAuthorizationByPayerUseCase {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final OutboundMessageFactory messageFactory;
    private final Clock clock;

    @Override
    public ProductType supportedProductType() {
        return ProductType.PIX_AUTOMATICO;
    }

    @Override
    public CommandExecutionResult<AuthorizationCommandOutput> cancelByPayer(CancelAuthorizationByPayerInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(input.idempotencyKey());
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        CancellationReason reason = CancellationReason.fromCode(input.cancellationReason());
        if (!reason.isAllowedForPayer()) {
            throw new DomainValidationException("Cancellation reason " + reason + " is not allowed for payer");
        }
        Document cancelerDoc = new Document(input.cancelerDocument());
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(recurrenceUuid, idempotencyKey, input, () -> {
            Instant now = Instant.now(clock);
            Authorization authorization = authorizations.ofId(recurrenceId)
                    .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));

            if (authorization.isCanceled()) {
                AuthorizationCommandOutput existingCanceled = AuthorizationCommandOutput.fromAuthorization(
                        authorization,
                        true,
                        MandateStatus.CCLD.name(),
                        null
                );
                log.info("Idempotent payer cancel no-op for already CANCELED recurrenceId={}", recurrenceId);
                return CommandOutcome.eventOnly(
                        authorization,
                        "AUTHORIZATION_CANCEL_IDEMPOTENT_NOOP",
                        recurrenceId.value(),
                        existingCanceled,
                        OutboundDestination.NONE,
                        null,
                        now
                );
            }

            authorization.cancelByPayer(reason, cancelerDoc, now);
            String outboundJson = messageFactory.createPayerCancellationJson(authorization, now);
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    authorization,
                    true,
                    MandateStatus.CCLD.name(),
                    null
            );
            log.info("Canceled authorization by payer recurrenceId={} requestId={} reason={}",
                    recurrenceId, authorization.sortKeyValue(), reason);
            return CommandOutcome.stateAndEvent(
                    authorization,
                    "AUTHORIZATION_CANCELED_BY_PAYER",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.CANCELLATION_REQUEST_OUTBOUND,
                    outboundJson,
                    now
            );
        });
    }

    public CommandExecutionResult<AuthorizationCommandOutput> cancelByReceiver(CancelAuthorizationByReceiverInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(
                FieldValidations.requireNonBlank(input.cancellationId(), "cancellationId")
        );
        String rawRecurrenceId = FieldValidations.requireNonBlank(input.recurrenceId(), "recurrenceId");
        UUID recurrenceUuid = DeterministicUuid.fromRawKey(rawRecurrenceId);

        return unitOfWork.executeIdempotent(
                recurrenceUuid,
                idempotencyKey,
                input,
                () -> processReceiverCancellation(input, recurrenceUuid)
        );
    }

    private CommandOutcome processReceiverCancellation(CancelAuthorizationByReceiverInput input, UUID recurrenceUuid) {
        Instant now = Instant.now(clock);
        Authorization foundAuthorization = null;
        try {
            new MessageId(input.messageId());
            new Ispb(input.senderIspb());
            CancellationId cancellationId = new CancellationId(input.cancellationId());
            RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
            CancellationReason reason = CancellationReason.fromCode(input.cancellationReason());
            Document cancelerDoc = new Document(input.cancelerDocument());

            Optional<Authorization> existingOpt = resolveTargetForReceiverCancellation(recurrenceId, input.requestId());
            if (existingOpt.isEmpty()) {
                return buildReceiverRejection(input, recurrenceUuid, null, RejectionReason.MD01, now);
            }

            foundAuthorization = existingOpt.get();
            foundAuthorization.cancelByReceiver(reason, cancelerDoc, input.canceledAt() == null ? now : input.canceledAt());
            String outboundJson = messageFactory.createReceiverCancellationAcceptedJson(
                    foundAuthorization,
                    cancellationId.value(),
                    now
            );
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    foundAuthorization,
                    true,
                    MandateStatus.CCLD.name(),
                    null
            );
            log.info("Canceled authorization by receiver recurrenceId={} requestId={} reason={}",
                    recurrenceId, foundAuthorization.sortKeyValue(), reason);
            return CommandOutcome.stateAndEvent(
                    foundAuthorization,
                    "AUTHORIZATION_CANCELED_BY_RECEIVER",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                    outboundJson,
                    now
            );
        } catch (AuthorizationConflictException ex) {
            return buildReceiverRejection(input, recurrenceUuid, foundAuthorization, ex.rejectionReason(), now);
        } catch (DomainValidationException ex) {
            return buildReceiverRejection(input, recurrenceUuid, foundAuthorization, RejectionReason.AP10, now);
        }
    }

    private Optional<Authorization> resolveTargetForReceiverCancellation(RecurrenceId recurrenceId, String rawRequestId) {
        if (rawRequestId != null && !rawRequestId.isBlank()) {
            RequestId requestId = new RequestId(rawRequestId);
            return authorizations.ofRecurrenceAndRequestId(recurrenceId, requestId.value());
        }
        return authorizations.ofId(recurrenceId);
    }

    private CommandOutcome buildReceiverRejection(
            CancelAuthorizationByReceiverInput input,
            UUID recurrenceUuid,
            Authorization existing,
            RejectionReason reason,
            Instant now
    ) {
        String outboundJson = messageFactory.createReceiverCancellationRejectedJson(
                input.recurrenceId(),
                input.cancellationId(),
                reason,
                now
        );
        AuthorizationCommandOutput output = AuthorizationCommandOutput.rejectedWithoutState(
                input.recurrenceId(),
                recurrenceUuid,
                input.cancellationId(),
                reason.name(),
                now
        );
        AuthorizationStateSnapshot stateSnapshot = AuthorizationStateSnapshot.fromRejectedCancellation(
                input,
                recurrenceUuid,
                existing,
                reason,
                now
        );
        return CommandOutcome.eventOnlyWithSnapshot(
                stateSnapshot,
                "RECEIVER_CANCELLATION_REJECTED",
                input.recurrenceId(),
                output,
                OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                outboundJson,
                now
        );
    }
}
