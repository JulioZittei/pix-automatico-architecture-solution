package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.ConfirmAuthorizationInput;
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
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class ConfirmAuthorizationCommandService {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final OutboundMessageFactory messageFactory;
    private final Clock clock;

    public CommandExecutionResult<AuthorizationCommandOutput> execute(ConfirmAuthorizationInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(input.idempotencyKey());
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        Integer journeyNumber = FieldValidations.requireNonNull(input.journey(), "journey");
        JourneyType expectedJourney = JourneyType.fromNumber(journeyNumber);
        MunicipalityCode municipality = MunicipalityCode.ofNullable(input.payerMunicipalityCode());
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(recurrenceUuid, idempotencyKey, input, () -> {
            Instant now = Instant.now(clock);
            Authorization authorization = authorizations.ofId(recurrenceId)
                    .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));

            authorization.requestConfirmation(municipality, expectedJourney, now);
            String outboundJson = messageFactory.createUserConfirmedJson(authorization, now);
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    authorization,
                    true,
                    MandateStatus.CFDB.name(),
                    null
            );
            log.info("Requested confirmation for authorization recurrenceId={} journey={}", recurrenceId, authorization.journey());
            return CommandOutcome.stateAndEvent(
                    authorization,
                    "AUTHORIZATION_CONFIRMATION_SENT",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                    outboundJson,
                    now
            );
        });
    }
}
