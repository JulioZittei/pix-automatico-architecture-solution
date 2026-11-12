package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record AuthorizationEvent(
        UUID recurrenceUuid,
        IdempotencyKey idempotencyKey,
        UUID eventId,
        String eventType,
        String recurrenceId,
        String payloadHash,
        String responseSnapshot,
        String stateSnapshot,
        OutboundDestination outboundDestination,
        String outboundPayload,
        Instant createdAt,
        long ttl
) {
    private static final Duration RETENTION = Duration.ofDays(7);

    public AuthorizationEvent {
        FieldValidations.requireNonNull(recurrenceUuid, "recurrenceUuid");
        FieldValidations.requireNonNull(idempotencyKey, "idempotencyKey");
        FieldValidations.requireNonNull(eventId, "eventId");
        eventType = FieldValidations.requireNonBlank(eventType, "eventType");
        recurrenceId = FieldValidations.requireNonBlank(recurrenceId, "recurrenceId");
        payloadHash = FieldValidations.requireNonBlank(payloadHash, "payloadHash");
        responseSnapshot = FieldValidations.requireNonBlank(responseSnapshot, "responseSnapshot");
        stateSnapshot = FieldValidations.requireNonBlank(stateSnapshot, "stateSnapshot");
        FieldValidations.requireNonNull(outboundDestination, "outboundDestination");
        FieldValidations.requireNonNull(createdAt, "createdAt");
    }

    public static AuthorizationEvent create(
            UUID recurrenceUuid,
            IdempotencyKey idempotencyKey,
            String eventType,
            String recurrenceId,
            String payloadHash,
            String responseSnapshot,
            String stateSnapshot,
            OutboundDestination outboundDestination,
            String outboundPayload,
            Instant createdAt
    ) {
        long ttlEpochSeconds = createdAt.plus(RETENTION).getEpochSecond();
        return new AuthorizationEvent(
                recurrenceUuid,
                idempotencyKey,
                UUID.randomUUID(),
                eventType,
                recurrenceId,
                payloadHash,
                responseSnapshot,
                stateSnapshot,
                outboundDestination,
                outboundPayload,
                createdAt,
                ttlEpochSeconds
        );
    }
}
