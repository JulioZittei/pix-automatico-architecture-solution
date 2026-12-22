package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByPayerInput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
public abstract class AbstractInternalProductCancelAuthorizationService implements CancelAuthorizationByPayerUseCase {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final Clock clock;

    protected abstract String canceledEventType();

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

            if (authorization.productType() != supportedProductType()) {
                throw new DomainValidationException(
                        "Product type mismatch: expected " + authorization.productType() + " but received " + supportedProductType()
                );
            }

            if (authorization.isCanceled()) {
                AuthorizationCommandOutput existingCanceled = AuthorizationCommandOutput.fromAuthorization(
                        authorization,
                        true,
                        MandateStatus.CCLD.name(),
                        null
                );
                log.info("Idempotent payer cancel no-op for already CANCELED {} recurrenceId={}",
                        supportedProductType(), recurrenceId);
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
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    authorization,
                    true,
                    MandateStatus.CCLD.name(),
                    null
            );
            log.info("Canceled {} authorization by payer recurrenceId={} reason={}",
                    supportedProductType(), recurrenceId, reason);
            return CommandOutcome.stateAndEvent(
                    authorization,
                    canceledEventType(),
                    recurrenceId.value(),
                    output,
                    OutboundDestination.NONE,
                    null,
                    now
            );
        });
    }
}
