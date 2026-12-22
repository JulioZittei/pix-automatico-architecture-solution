package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
import br.com.anybank.pixautomatico.command.infrastructure.logging.LogMasker;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationFactory;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
public abstract class AbstractActiveProductCreateAuthorizationService implements CreateAuthorizationUseCase {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final Clock clock;

    protected abstract String createdEventType();

    @Override
    public CommandExecutionResult<AuthorizationCommandOutput> execute(UpsertQrCodeAuthorizationInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(input.idempotencyKey());
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        RecurrenceType.fromCode(input.recurrenceType());
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(
                recurrenceUuid,
                idempotencyKey,
                input,
                () -> createActiveConsent(input, recurrenceId)
        );
    }

    private CommandOutcome createActiveConsent(UpsertQrCodeAuthorizationInput input, RecurrenceId recurrenceId) {
        Instant now = Instant.now(clock);
        if (authorizations.ofId(recurrenceId).isPresent()) {
            throw new AuthorizationConflictException(
                    "Authorization already exists for recurrenceId: " + recurrenceId.value()
            );
        }

        Authorization created = AuthorizationFactory.createActiveConsent(
                supportedProductType(),
                recurrenceId,
                Frequency.fromCode(input.frequency()),
                DomainInputTranslator.toCollectionDates(input.firstCollectionDate(), input.finalCollectionDate()),
                DomainInputTranslator.toAmountPolicy(input.amount(), input.maximumAmountFloor()),
                DomainInputTranslator.toCreditor(input.creditor()),
                DomainInputTranslator.toPayer(input.payer()),
                DomainInputTranslator.toDebtor(input.debtor()),
                DomainInputTranslator.toContractReference(input.contractNumber(), input.description()),
                input.recurrenceCreatedAt() == null ? now : input.recurrenceCreatedAt(),
                now
        );

        log.info("Created active {} authorization recurrenceId={} payerDoc={}",
                supportedProductType(), created.id(), LogMasker.maskDocument(created.payerDocumentValue()));

        AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                created,
                true,
                MandateStatus.CFDB.name(),
                null
        );
        return CommandOutcome.stateAndEvent(
                created,
                createdEventType(),
                created.id().value(),
                output,
                OutboundDestination.NONE,
                null,
                now
        );
    }
}
