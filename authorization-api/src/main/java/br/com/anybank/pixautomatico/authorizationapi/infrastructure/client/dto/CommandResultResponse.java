package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommandResultResponse(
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
}
