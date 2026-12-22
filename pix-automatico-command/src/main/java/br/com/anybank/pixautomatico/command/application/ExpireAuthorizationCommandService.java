package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.ExpireAuthorizationInput;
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
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class ExpireAuthorizationCommandService {

    private static final String EXPIRATION_IDEMPOTENCY_NAMESPACE = "EXPIRATION";

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final Clock clock;

    public int expireOverduePending(int batchSize) {
        Instant now = Instant.now(clock);
        List<Authorization> overdue = authorizations.expiredPendingBefore(now, batchSize);
        int expiredCount = 0;
        for (Authorization candidate : overdue) {
            expiredCount += expireSingleCandidate(candidate);
        }
        return expiredCount;
    }

    private int expireSingleCandidate(Authorization candidate) {
        String recurrenceId = candidate.id().value();
        String sortKeyValue = candidate.sortKeyValue();
        String deterministicIdempotencyUuid = IdempotencyKey.fromComposite(
                EXPIRATION_IDEMPOTENCY_NAMESPACE,
                recurrenceId + ":" + sortKeyValue
        ).value();
        try {
            CommandExecutionResult<AuthorizationCommandOutput> result = expire(
                    new ExpireAuthorizationInput(deterministicIdempotencyUuid, recurrenceId, sortKeyValue)
            );
            return result.replayedFromIdempotency() ? 0 : 1;
        } catch (AuthorizationConflictException | AuthorizationNotFoundException ex) {
            log.debug("Skipping concurrent expiration for recurrenceId={} requestId={}: {}",
                    recurrenceId, sortKeyValue, ex.getMessage());
            return 0;
        }
    }

    public CommandExecutionResult<AuthorizationCommandOutput> expire(ExpireAuthorizationInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(input.idempotencyKey());
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        String requestId = FieldValidations.requireNonBlank(input.requestId(), "requestId");
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(recurrenceUuid, idempotencyKey, input, () -> {
            Instant now = Instant.now(clock);
            Authorization authorization = authorizations.ofRecurrenceAndRequestId(recurrenceId, requestId)
                    .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));

            authorization.expire(now);
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    authorization,
                    null,
                    null,
                    null
            );
            return CommandOutcome.stateAndEvent(
                    authorization,
                    "AUTHORIZATION_EXPIRED",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.NONE,
                    null,
                    now
            );
        });
    }
}
