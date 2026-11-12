package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AcknowledgeAuthorizationInput;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.MessageId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class AcknowledgeAuthorizationCommandService {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final OutboundMessageFactory messageFactory;
    private final Clock clock;

    public CommandExecutionResult<AuthorizationCommandOutput> execute(AcknowledgeAuthorizationInput input) {
        FieldValidations.requireNonNull(input, "input");
        new MessageId(input.messageId());
        new Ispb(input.senderIspb());
        StatusInformationId statusInfoId = new StatusInformationId(input.statusInformationId());
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        IdempotencyKey idempotencyKey = IdempotencyKey.fromComposite("ACK", statusInfoId.value());
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(recurrenceUuid, idempotencyKey, input, () -> {
            Instant now = Instant.now(clock);
            Authorization authorization = authorizations.ofId(recurrenceId)
                    .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));

            if (authorization.isPending()) {
                return handlePendingAuthorizationResponse(authorization, recurrenceId, input, now);
            }
            if (authorization.isCanceled()) {
                return handleCanceledAuthorizationResponse(authorization, recurrenceId, input, now);
            }
            throw new AuthorizationConflictException(
                    "Cannot process receiver response for authorization in status " + authorization.status()
            );
        });
    }

    private CommandOutcome handlePendingAuthorizationResponse(
            Authorization authorization,
            RecurrenceId recurrenceId,
            AcknowledgeAuthorizationInput input,
            Instant now
    ) {
        if (Boolean.TRUE.equals(input.accepted())) {
            authorization.confirmByReceiver(now);
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    authorization,
                    true,
                    MandateStatus.CFDB.name(),
                    null
            );
            log.info("Confirmed authorization after receiver acceptance recurrenceId={}", recurrenceId);
            return CommandOutcome.stateAndEvent(
                    authorization,
                    "AUTHORIZATION_CONFIRMED",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.NONE,
                    null,
                    now
            );
        }

        RejectionReason reason = resolveRejectionReason(input.rejectionReason());
        authorization.rejectByReceiver(reason, now);
        AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                authorization,
                false,
                null,
                reason.name()
        );
        log.warn("Authorization rejected by receiver recurrenceId={} reason={}", recurrenceId, reason);
        return CommandOutcome.stateAndEvent(
                authorization,
                "AUTHORIZATION_REJECTED_BY_RECEIVER",
                recurrenceId.value(),
                output,
                OutboundDestination.NONE,
                null,
                now
        );
    }

    private CommandOutcome handleCanceledAuthorizationResponse(
            Authorization authorization,
            RecurrenceId recurrenceId,
            AcknowledgeAuthorizationInput input,
            Instant now
    ) {
        if (Boolean.TRUE.equals(input.accepted())) {
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    authorization,
                    true,
                    MandateStatus.CCLD.name(),
                    null
            );
            log.info("Receiver acknowledged payer cancellation recurrenceId={}", recurrenceId);
            return CommandOutcome.eventOnly(
                    authorization,
                    "CANCELLATION_ACKNOWLEDGED_BY_RECEIVER",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.NONE,
                    null,
                    now
            );
        }

        String retryOutboundJson = messageFactory.createPayerCancellationJson(authorization, now);
        AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                authorization,
                false,
                MandateStatus.CCLD.name(),
                input.rejectionReason()
        );
        log.warn("Receiver rejected payer cancellation; resending cancellation request recurrenceId={} reason={}",
                recurrenceId, input.rejectionReason());
        return CommandOutcome.eventOnly(
                authorization,
                "CANCELLATION_RESENT_TO_RECEIVER",
                recurrenceId.value(),
                output,
                OutboundDestination.CANCELLATION_REQUEST_OUTBOUND,
                retryOutboundJson,
                now
        );
    }

    private static RejectionReason resolveRejectionReason(String rawReason) {
        if (rawReason == null || rawReason.isBlank()) {
            return RejectionReason.CH16;
        }
        return RejectionReason.fromCode(rawReason);
    }
}
