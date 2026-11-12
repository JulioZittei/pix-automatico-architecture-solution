package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
import br.com.anybank.pixautomatico.command.infrastructure.logging.LogMasker;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class UpsertQrCodeAuthorizationCommandService {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final Clock clock;

    public CommandExecutionResult<AuthorizationCommandOutput> execute(UpsertQrCodeAuthorizationInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(input.idempotencyKey());
        Integer journeyNumber = FieldValidations.requireNonNull(input.journey(), "journey");
        JourneyType journey = JourneyType.fromQrCodeJourneyNumber(journeyNumber);
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        RecurrenceType.fromCode(input.recurrenceType());
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(
                recurrenceUuid,
                idempotencyKey,
                input,
                () -> upsertFromQrCode(input, recurrenceId, journey)
        );
    }

    private CommandOutcome upsertFromQrCode(
            UpsertQrCodeAuthorizationInput input,
            RecurrenceId recurrenceId,
            JourneyType journey
    ) {
        Instant now = Instant.now(clock);
        Optional<Authorization> existingOpt = authorizations.ofId(recurrenceId);
        if (existingOpt.isPresent()) {
            Authorization existing = existingOpt.get();
            existing.refreshFromQrCode(
                    journey,
                    Frequency.fromCode(input.frequency()),
                    DomainInputTranslator.toCollectionDates(input.firstCollectionDate(), input.finalCollectionDate()),
                    DomainInputTranslator.toAmountPolicy(input.amount(), input.maximumAmountFloor()),
                    DomainInputTranslator.toCreditor(input.creditor()),
                    DomainInputTranslator.toPayer(input.payer()),
                    DomainInputTranslator.toDebtor(input.debtor()),
                    DomainInputTranslator.toContractReference(input.contractNumber(), input.description()),
                    now
            );
            log.info("Refreshed PENDING QR Code authorization recurrenceId={} journey={} payerDoc={}",
                    existing.id(), journey, LogMasker.maskDocument(existing.payerDocumentValue()));
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(existing, null, null, null);
            return CommandOutcome.stateAndEvent(
                    existing,
                    "QR_CODE_AUTHORIZATION_REFRESHED",
                    existing.id().value(),
                    output,
                    OutboundDestination.NONE,
                    null,
                    now
            );
        }

        Authorization created = Authorization.scanQrCode(
                recurrenceId,
                journey,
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
        log.info("Created PENDING QR Code authorization recurrenceId={} journey={} payerDoc={}",
                created.id(), journey, LogMasker.maskDocument(created.payerDocumentValue()));
        AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(created, null, null, null);
        return CommandOutcome.stateAndEvent(
                created,
                "QR_CODE_AUTHORIZATION_SCANNED",
                created.id().value(),
                output,
                OutboundDestination.NONE,
                null,
                now
        );
    }
}

