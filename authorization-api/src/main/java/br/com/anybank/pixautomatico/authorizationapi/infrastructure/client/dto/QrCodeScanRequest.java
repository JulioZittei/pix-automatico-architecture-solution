package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record QrCodeScanRequest(
        @NotNull @Min(2) @Max(4) Integer journey,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.RECURRENCE_ID) String recurrenceId,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.RECURRENCE_TYPE) String recurrenceType,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.FREQUENCY) String frequency,
        @NotNull LocalDate firstCollectionDate,
        LocalDate finalCollectionDate,
        @DecimalMin("0.01") @Digits(integer = 16, fraction = 2) BigDecimal amount,
        @DecimalMin("0.01") @Digits(integer = 16, fraction = 2) BigDecimal maximumAmountFloor,
        @NotNull @Valid PartyCreditorDto creditor,
        @NotNull @Valid PartyPayerDto payer,
        @Valid PartyDebtorDto debtor,
        @NotBlank @Size(max = 35) String contractNumber,
        @Size(max = 35) String description,
        Instant recurrenceCreatedAt
) {
}
