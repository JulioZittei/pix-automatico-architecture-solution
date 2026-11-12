package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationStateSnapshot;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;

import java.time.Instant;

public record CommandOutcome(
        Authorization authorization,
        AuthorizationStateSnapshot stateSnapshot,
        String eventType,
        String recurrenceId,
        AuthorizationCommandOutput output,
        OutboundDestination outboundDestination,
        String outboundPayload,
        Instant occurredAt
) {

    public static CommandOutcome stateAndEvent(
            Authorization authorization,
            String eventType,
            String recurrenceId,
            AuthorizationCommandOutput output,
            OutboundDestination outboundDestination,
            String outboundPayload,
            Instant occurredAt
    ) {
        long nextVersion = authorization.version() == null ? 1L : authorization.version() + 1L;
        return new CommandOutcome(
                authorization,
                AuthorizationStateSnapshot.fromAuthorization(authorization, nextVersion),
                eventType,
                recurrenceId,
                output,
                outboundDestination,
                outboundPayload,
                occurredAt
        );
    }

    public static CommandOutcome eventOnly(
            Authorization existingAuthorization,
            String eventType,
            String recurrenceId,
            AuthorizationCommandOutput output,
            OutboundDestination outboundDestination,
            String outboundPayload,
            Instant occurredAt
    ) {
        return new CommandOutcome(
                null,
                AuthorizationStateSnapshot.fromAuthorization(existingAuthorization, existingAuthorization.version()),
                eventType,
                recurrenceId,
                output,
                outboundDestination,
                outboundPayload,
                occurredAt
        );
    }

    public static CommandOutcome eventOnlyWithSnapshot(
            AuthorizationStateSnapshot stateSnapshot,
            String eventType,
            String recurrenceId,
            AuthorizationCommandOutput output,
            OutboundDestination outboundDestination,
            String outboundPayload,
            Instant occurredAt
    ) {
        return new CommandOutcome(
                null,
                stateSnapshot,
                eventType,
                recurrenceId,
                output,
                outboundDestination,
                outboundPayload,
                occurredAt
        );
    }
}
