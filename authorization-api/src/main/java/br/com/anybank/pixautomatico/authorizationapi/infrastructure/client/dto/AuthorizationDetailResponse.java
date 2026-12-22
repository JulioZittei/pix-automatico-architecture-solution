package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationDetailResponse(
        String productType,
        String recurrenceId,
        String recurrenceUuid,
        String accountUuid,
        String requestId,
        Integer journey,
        String status,
        String recurrenceType,
        String frequency,
        LocalDate firstCollectionDate,
        LocalDate finalCollectionDate,
        Boolean mandatory,
        BigDecimal amount,
        BigDecimal maximumAmountFloor,
        PartyCreditorDto creditor,
        PartyPayerDto payer,
        PartyDebtorDto debtor,
        String contractNumber,
        String description,
        String payerMunicipalityCode,
        String rejectionReason,
        String cancellationReason,
        String cancelerDocument,
        Instant recurrenceCreatedAt,
        Instant requestCreatedAt,
        Instant requestExpiresAt,
        Instant updatedAt,
        Instant authorizedAt,
        Instant canceledAt,
        Long version
) {
}
