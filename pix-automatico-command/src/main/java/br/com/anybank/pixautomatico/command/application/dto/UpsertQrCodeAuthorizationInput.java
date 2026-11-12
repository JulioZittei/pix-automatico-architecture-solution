package br.com.anybank.pixautomatico.command.application.dto;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Builder
public record UpsertQrCodeAuthorizationInput(
        String idempotencyKey,
        Integer journey,
        String recurrenceId,
        String recurrenceType,
        String frequency,
        LocalDate firstCollectionDate,
        LocalDate finalCollectionDate,
        BigDecimal amount,
        BigDecimal maximumAmountFloor,
        CreditorData creditor,
        PayerData payer,
        DebtorData debtor,
        String contractNumber,
        String description,
        Instant recurrenceCreatedAt
) {
}

