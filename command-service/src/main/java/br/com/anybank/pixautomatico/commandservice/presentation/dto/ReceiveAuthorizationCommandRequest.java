package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.command.application.dto.DebtorData;
import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import br.com.anybank.pixautomatico.command.application.dto.ReceiveAuthorizationRequestInput;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ReceiveAuthorizationCommandRequest(
        String messageId,
        String senderIspb,
        @NotBlank String recurrenceId,
        @NotBlank @Size(max = 64) String requestId,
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
    public ReceiveAuthorizationRequestInput toInput() {
        return new ReceiveAuthorizationRequestInput(
                messageId,
                senderIspb,
                recurrenceId,
                requestId,
                recurrenceType,
                frequency,
                firstCollectionDate,
                finalCollectionDate,
                mandatory,
                amount,
                maximumAmountFloor,
                creditor,
                payer,
                debtor,
                contractNumber,
                description,
                recurrenceCreatedAt,
                requestCreatedAt,
                requestExpiresAt
        );
    }
}

