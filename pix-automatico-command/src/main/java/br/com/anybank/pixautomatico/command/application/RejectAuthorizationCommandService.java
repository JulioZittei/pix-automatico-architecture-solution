package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.RejectAuthorizationInput;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class RejectAuthorizationCommandService implements RejectAuthorizationUseCase {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final OutboundMessageFactory messageFactory;
    private final Clock clock;

    @Override
    public ProductType supportedProductType() {
        return ProductType.PIX_AUTOMATICO;
    }

    @Override
    public CommandExecutionResult<AuthorizationCommandOutput> execute(RejectAuthorizationInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(input.idempotencyKey());
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        RequestId requestId = new RequestId(FieldValidations.requireNonBlank(input.requestId(), "requestId"));
        Integer journeyNumber = FieldValidations.requireNonNull(input.journey(), "journey");
        JourneyType expectedJourney = JourneyType.fromNumber(journeyNumber);
        RejectionReason reason = RejectionReason.fromCode(input.rejectionReason());
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(recurrenceUuid, idempotencyKey, input, () -> {
            Instant now = Instant.now(clock);
            Authorization authorization = authorizations.ofRecurrenceAndRequestId(recurrenceId, requestId.value())
                    .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));

            authorization.reject(reason, expectedJourney, now);
            String outboundJson = messageFactory.createUserRejectedJson(authorization, reason, now);
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    authorization,
                    false,
                    null,
                    reason.name()
            );
            log.info("Rejected authorization recurrenceId={} requestId={} reason={}", recurrenceId, requestId, reason);
            return CommandOutcome.stateAndEvent(
                    authorization,
                    "AUTHORIZATION_REJECTED_BY_PAYER",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                    outboundJson,
                    now
            );
        });
    }
}
