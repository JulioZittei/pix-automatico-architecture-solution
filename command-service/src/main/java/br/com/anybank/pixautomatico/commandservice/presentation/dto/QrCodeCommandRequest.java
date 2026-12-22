package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.DdaGroup;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.EmprestimoGroup;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.PixAutomaticoGroup;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.QrCodeCommandRequestGroupSequenceProvider;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.SeguroGroup;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.group.GroupSequenceProvider;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@GroupSequenceProvider(QrCodeCommandRequestGroupSequenceProvider.class)
public record QrCodeCommandRequest(
        @NotNull(groups = PixAutomaticoGroup.class)
        @Min(value = 2, groups = PixAutomaticoGroup.class)
        @Max(value = 4, groups = PixAutomaticoGroup.class)
        Integer journey,

        @NotBlank
        @Pattern(regexp = CommandValidationPatterns.RECURRENCE_ID, groups = PixAutomaticoGroup.class)
        @Pattern(
                regexp = CommandValidationPatterns.GENERIC_RECURRENCE_ID,
                groups = {DdaGroup.class, SeguroGroup.class, EmprestimoGroup.class}
        )
        String recurrenceId,

        @NotBlank @Pattern(regexp = CommandValidationPatterns.RECURRENCE_TYPE) String recurrenceType,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.FREQUENCY) String frequency,
        @NotNull LocalDate firstCollectionDate,
        @NotNull(groups = {SeguroGroup.class, EmprestimoGroup.class}) LocalDate finalCollectionDate,
        @NotNull(groups = {SeguroGroup.class, EmprestimoGroup.class})
        @DecimalMin("0.01")
        @Digits(integer = 16, fraction = 2)
        BigDecimal amount,
        @Null(groups = {SeguroGroup.class, EmprestimoGroup.class})
        @DecimalMin("0.01")
        @Digits(integer = 16, fraction = 2)
        BigDecimal maximumAmountFloor,
        @NotNull @Valid CreditorCommandRequest creditor,
        @NotNull @Valid PayerCommandRequest payer,
        @Valid DebtorCommandRequest debtor,
        @NotBlank(groups = {PixAutomaticoGroup.class, SeguroGroup.class, EmprestimoGroup.class})
        @Size(max = 35)
        String contractNumber,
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
