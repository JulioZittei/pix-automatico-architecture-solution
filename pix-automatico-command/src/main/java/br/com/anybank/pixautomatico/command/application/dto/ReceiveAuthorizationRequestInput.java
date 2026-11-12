package br.com.anybank.pixautomatico.command.application.dto;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Builder
public record ReceiveAuthorizationRequestInput(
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
        CreditorData creditor,
        PayerData payer,
        DebtorData debtor,
        String contractNumber,
        String description,
        Instant recurrenceCreatedAt,
        Instant requestCreatedAt,
        Instant requestExpiresAt
) {
}

