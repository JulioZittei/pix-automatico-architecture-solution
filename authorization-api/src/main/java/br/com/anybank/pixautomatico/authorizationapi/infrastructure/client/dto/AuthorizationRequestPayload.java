package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record AuthorizationRequestPayload(
        String messageId,
        String senderIspb,
        String recurrenceId,
        String requestId,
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
        Instant recurrenceCreatedAt,
        Instant requestCreatedAt,
        Instant requestExpiresAt
) {
}

