package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.AuthorizationRequestGroupSequenceProvider;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.DdaGroup;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.EmprestimoGroup;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.PixAutomaticoGroup;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.SeguroGroup;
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

@GroupSequenceProvider(AuthorizationRequestGroupSequenceProvider.class)
public record AuthorizationRequest(
        @NotNull(groups = PixAutomaticoGroup.class)
        @Min(value = 2, groups = PixAutomaticoGroup.class)
        @Max(value = 4, groups = PixAutomaticoGroup.class)
        Integer journey,

        @NotBlank
        @Pattern(regexp = RequestValidationPatterns.RECURRENCE_ID, groups = PixAutomaticoGroup.class)
        @Pattern(
                regexp = RequestValidationPatterns.GENERIC_RECURRENCE_ID,
                groups = {DdaGroup.class, SeguroGroup.class, EmprestimoGroup.class}
        )
        String recurrenceId,

        @NotBlank @Pattern(regexp = RequestValidationPatterns.RECURRENCE_TYPE) String recurrenceType,
        @NotBlank @Pattern(regexp = RequestValidationPatterns.FREQUENCY) String frequency,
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
        @NotNull @Valid PartyCreditorDto creditor,
        @NotNull @Valid PartyPayerDto payer,
        @Valid PartyDebtorDto debtor,
        @NotBlank(groups = {PixAutomaticoGroup.class, SeguroGroup.class, EmprestimoGroup.class})
        @Size(max = 35)
        String contractNumber,
        @Size(max = 35) String description,
        Instant recurrenceCreatedAt
) {
}
