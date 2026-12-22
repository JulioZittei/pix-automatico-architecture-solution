package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationSummaryResponse(
        String productType,
        String recurrenceId,
        String recurrenceUuid,
        String requestId,
        Integer journey,
        String status,
        String frequency,
        LocalDate firstCollectionDate,
        BigDecimal amount,
        BigDecimal maximumAmountFloor,
        String creditorName,
        String creditorDocument,
        String contractNumber,
        Instant requestExpiresAt,
        Instant updatedAt
) {
}
