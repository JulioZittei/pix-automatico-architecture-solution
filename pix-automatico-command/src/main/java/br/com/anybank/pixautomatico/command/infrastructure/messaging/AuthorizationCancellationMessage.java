package br.com.anybank.pixautomatico.command.infrastructure.messaging;

import br.com.anybank.pixautomatico.command.application.dto.CancelerData;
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
public record AuthorizationCancellationMessage(
        String messageId,
        String senderIspb,
        Instant createdAt,
        String cancellationId,
        String recurrenceId,
        String cancellationReason,
        CancelerData canceler,
        String cancelerDocument,
        String recurrenceType,
        String frequency,
        LocalDate firstCollectionDate,
        LocalDate finalCollectionDate,
        boolean mandatory,
        BigDecimal amount,
        CreditorData creditor,
        PayerData payer,
        DebtorData debtor,
        String contractNumber,
        String description,
        Instant recurrenceCreatedAt,
        Instant canceledAt
) {
}
