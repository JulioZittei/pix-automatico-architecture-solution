package br.com.anybank.pixautomatico.query.application.dto;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationSummaryOutput(
        String recurrenceId,
        String recurrenceUuid,
        int journey,
        String status,
        String frequency,
        LocalDate firstCollectionDate,
        BigDecimal amount,
        BigDecimal maximumAmountFloor,
        String creditorName,
        String creditorDocument,
        String contractNumber,
        Instant requestExpiresAt,
        Instant updatedAt
) {

    public static AuthorizationSummaryOutput fromDomain(Authorization auth, String projectedStatus) {
        return new AuthorizationSummaryOutput(
                auth.id().value(),
                auth.recurrenceUuid().toString(),
                auth.journey().number(),
                projectedStatus,
                auth.frequency().name(),
                auth.firstCollectionDate(),
                auth.fixedAmountValue(),
                auth.maximumAmountFloorValue(),
                auth.creditorName(),
                auth.creditorDocumentValue(),
                auth.contractNumber(),
                auth.requestExpiresAt(),
                auth.updatedAt()
        );
    }
}

