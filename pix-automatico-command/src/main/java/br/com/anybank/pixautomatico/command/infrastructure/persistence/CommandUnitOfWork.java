package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;

import java.util.UUID;
import java.util.function.Supplier;

public interface CommandUnitOfWork {

    CommandExecutionResult<AuthorizationCommandOutput> executeIdempotent(
            UUID recurrenceUuid,
            IdempotencyKey idempotencyKey,
            Object commandPayload,
            Supplier<CommandOutcome> outcomeSupplier
    );
}

