package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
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

public record QrCodeCommandRequest(
        @NotNull @Min(2) @Max(4) Integer journey,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.RECURRENCE_ID) String recurrenceId,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.RECURRENCE_TYPE) String recurrenceType,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.FREQUENCY) String frequency,
        @NotNull LocalDate firstCollectionDate,
        LocalDate finalCollectionDate,
        @DecimalMin("0.01") @Digits(integer = 16, fraction = 2) BigDecimal amount,
        @DecimalMin("0.01") @Digits(integer = 16, fraction = 2) BigDecimal maximumAmountFloor,
        @NotNull @Valid CreditorCommandRequest creditor,
        @NotNull @Valid PayerCommandRequest payer,
        @Valid DebtorCommandRequest debtor,
        @NotBlank @Size(max = 35) String contractNumber,
        @Size(max = 35) String description,
        Instant recurrenceCreatedAt
) {
    public UpsertQrCodeAuthorizationInput toInput(String idempotencyKey) {
        return new UpsertQrCodeAuthorizationInput(
                idempotencyKey,
                journey,
                recurrenceId,
                recurrenceType,
                frequency,
                firstCollectionDate,
                finalCollectionDate,
                amount,
                maximumAmountFloor,
                creditor.toData(),
                payer.toData(),
                debtor == null ? null : debtor.toData(),
                contractNumber,
                description,
                recurrenceCreatedAt
        );
    }
}
