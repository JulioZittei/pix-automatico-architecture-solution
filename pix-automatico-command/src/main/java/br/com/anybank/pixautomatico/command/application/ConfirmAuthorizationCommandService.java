package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.ConfirmAuthorizationInput;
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
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@ApplicationService
@RequiredArgsConstructor
public class ConfirmAuthorizationCommandService implements ConfirmAuthorizationUseCase {

    private final Authorizations authorizations;
    private final CommandUnitOfWork unitOfWork;
    private final OutboundMessageFactory messageFactory;
    private final Clock clock;

    @Override
    public ProductType supportedProductType() {
        return ProductType.PIX_AUTOMATICO;
    }

    @Override
    public CommandExecutionResult<AuthorizationCommandOutput> execute(ConfirmAuthorizationInput input) {
        FieldValidations.requireNonNull(input, "input");
        IdempotencyKey idempotencyKey = new IdempotencyKey(input.idempotencyKey());
        RecurrenceId recurrenceId = new RecurrenceId(input.recurrenceId());
        Integer journeyNumber = FieldValidations.requireNonNull(input.journey(), "journey");
        JourneyType expectedJourney = JourneyType.fromNumber(journeyNumber);
        String validatedSortKey = validateSortKeyForJourney(input.requestId(), expectedJourney);
        MunicipalityCode municipality = MunicipalityCode.ofNullable(input.payerMunicipalityCode());
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);

        return unitOfWork.executeIdempotent(recurrenceUuid, idempotencyKey, input, () -> {
            Instant now = Instant.now(clock);
            List<Authorization> allItems = authorizations.allOfRecurrenceId(recurrenceId);
            Authorization target = allItems.stream()
                    .filter(item -> item.sortKeyValue().equals(validatedSortKey))
                    .findFirst()
                    .orElseThrow(() -> new AuthorizationNotFoundException(recurrenceId.value()));

            List<Authorization> siblings = allItems.stream()
                    .filter(item -> item != target)
                    .toList();
            verifyNoSiblingAlreadyActivated(siblings, recurrenceId);

            target.requestConfirmation(municipality, expectedJourney, now);
            String outboundJson = messageFactory.createUserConfirmedJson(target, now);
            AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(
                    target,
                    true,
                    MandateStatus.CFDB.name(),
                    null
            );
            log.info("Requested confirmation for authorization recurrenceId={} requestId={} journey={}",
                    recurrenceId, validatedSortKey, target.journey());
            return CommandOutcome.stateAndEventWithSiblings(
                    target,
                    siblings,
                    "AUTHORIZATION_CONFIRMATION_SENT",
                    recurrenceId.value(),
                    output,
                    OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                    outboundJson,
                    now
            );
        });
    }

    private static String validateSortKeyForJourney(String rawRequestId, JourneyType expectedJourney) {
        String nonBlank = FieldValidations.requireNonBlank(rawRequestId, "requestId");
        if (expectedJourney == JourneyType.JOURNEY_1) {
            return new RequestId(nonBlank).value();
        }
        return new StatusInformationId(nonBlank).value();
    }

    private static void verifyNoSiblingAlreadyActivated(List<Authorization> siblings, RecurrenceId recurrenceId) {
        boolean anotherActive = siblings.stream().anyMatch(
                sibling -> sibling.isConfirmed() || sibling.isConfirmationDispatched()
        );
        if (anotherActive) {
            throw new AuthorizationConflictException(
                    "Another contract is already active or awaiting confirmation for recurrence " + recurrenceId.value()
            );
        }
    }
}
