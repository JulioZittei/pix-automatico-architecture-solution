package br.com.anybank.pixautomatico.command.application.dto;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationCommandOutput(
        String productType,
        String recurrenceId,
        String recurrenceUuid,
        String accountUuid,
        String requestId,
        Integer journey,
        String status,
        Boolean accepted,
        String mandateStatus,
        String rejectionReason,
        String cancellationReason,
        Instant updatedAt,
        Instant authorizedAt,
        Instant canceledAt
) {

    public static AuthorizationCommandOutput fromAuthorization(
            Authorization authorization,
            Boolean accepted,
            String mandateStatus,
            String rejectionReason
    ) {
        return new AuthorizationCommandOutput(
                authorization.productType().name(),
                authorization.id().value(),
                authorization.recurrenceUuid().toString(),
                authorization.accountUuid().toString(),
                authorization.requestIdValue(),
                authorization.journey() == null ? null : authorization.journey().number(),
                authorization.status().name(),
                accepted,
                mandateStatus,
                rejectionReason,
                authorization.cancellationReason() == null ? null : authorization.cancellationReason().name(),
                authorization.updatedAt(),
                authorization.authorizedAt(),
                authorization.canceledAt()
        );
    }

    public static AuthorizationCommandOutput rejectedWithoutState(
            String recurrenceId,
            UUID recurrenceUuid,
            String requestId,
            String rejectionReason,
            Instant timestamp
    ) {
        return new AuthorizationCommandOutput(
                "PIX_AUTOMATICO",
                recurrenceId,
                recurrenceUuid.toString(),
                null,
                requestId,
                null,
                "REJECTED",
                false,
                null,
                rejectionReason,
                null,
                timestamp,
                null,
                null
        );
    }
}
