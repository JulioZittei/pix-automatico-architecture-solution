package br.com.anybank.pixautomatico.command.infrastructure.messaging;

import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.command.application.dto.DebtorData;
import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationResponseMessage(
        String messageId,
        String senderIspb,
        Instant createdAt,
        String statusInformationId,
        String originalMessageReferenceId,
        String recurrenceId,
        boolean accepted,
        String rejectionReason,
        String mandateStatus,
        Integer journey,
        String recurrenceType,
        String frequency,
        LocalDate firstCollectionDate,
        LocalDate finalCollectionDate,
        Boolean mandatory,
        BigDecimal amount,
        BigDecimal maximumAmountFloor,
        CreditorData creditor,
        PayerData payer,
        String payerMunicipalityCode,
        DebtorData debtor,
        String contractNumber,
        String description,
        Instant recurrenceCreatedAt,
        Instant updatedAt,
        Instant authorizedAt
) {
}

