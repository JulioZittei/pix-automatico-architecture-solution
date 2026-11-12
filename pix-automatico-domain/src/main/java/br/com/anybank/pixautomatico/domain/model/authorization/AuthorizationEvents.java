package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;

import java.util.Optional;
import java.util.UUID;

public interface AuthorizationEvents {

    Optional<AuthorizationEvent> findByRecurrenceUuidAndIdempotencyKey(UUID recurrenceUuid, IdempotencyKey idempotencyKey);
}

