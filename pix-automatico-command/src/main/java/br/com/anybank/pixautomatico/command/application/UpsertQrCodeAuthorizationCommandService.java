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
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class UpsertQrCodeAuthorizationCommandService implements CreateAuthorizationUseCase {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final Clock clock;

    @Override
    public ProductType supportedProductType() {
        return ProductType.PIX_AUTOMATICO;
    }

    @Override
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
        List<Authorization> existingItems = authorizations.allOfRecurrenceId(recurrenceId);
        verifyNoActiveOrIncompatibleConsent(existingItems, recurrenceId);

        Optional<Authorization> existingQrOpt = existingItems.stream()
                .filter(Authorization::isQrCodeJourney)
                .findFirst();

        if (existingQrOpt.isPresent()) {
            Authorization existingQr = existingQrOpt.get();
            List<Authorization> siblings = existingItems.stream()
                    .filter(item -> item != existingQr)
                    .toList();
            existingQr.refreshFromQrCode(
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
            log.info("Refreshed PENDING QR Code authorization recurrenceId={} newStatusId={} journey={} payerDoc={}",
                    existingQr.id(), existingQr.sortKeyValue(), journey,
                    LogMasker.maskDocument(existingQr.payerDocumentValue()));
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(existingQr, null, null, null);
            return CommandOutcome.stateAndEventWithSiblings(
                    existingQr,
                    siblings,
                    "QR_CODE_AUTHORIZATION_REFRESHED",
                    existingQr.id().value(),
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
        log.info("Created PENDING QR Code authorization recurrenceId={} statusId={} journey={} payerDoc={}",
                created.id(), created.sortKeyValue(), journey, LogMasker.maskDocument(created.payerDocumentValue()));
        AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(created, null, null, null);
        return CommandOutcome.stateAndEventWithSiblings(
                created,
                existingItems,
                "QR_CODE_AUTHORIZATION_SCANNED",
                created.id().value(),
                output,
                OutboundDestination.NONE,
                null,
                now
        );
    }

    private static void verifyNoActiveOrIncompatibleConsent(
            List<Authorization> existingItems,
            RecurrenceId recurrenceId
    ) {
        boolean blocked = existingItems.stream().anyMatch(item ->
                item.productType() != ProductType.PIX_AUTOMATICO
                        || item.isConfirmed()
                        || item.isConfirmationDispatched()
        );
        if (blocked) {
            throw new AuthorizationConflictException(
                    "An active or confirming authorization already exists for recurrence " + recurrenceId.value()
            );
        }
    }
}
