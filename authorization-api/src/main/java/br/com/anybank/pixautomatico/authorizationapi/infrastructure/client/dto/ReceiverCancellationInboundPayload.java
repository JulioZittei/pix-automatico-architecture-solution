package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import java.time.Instant;

public record ReceiverCancellationInboundPayload(
        String messageId,
        String senderIspb,
        String cancellationId,
        String recurrenceId,
        String requestId,
        String cancellationReason,
        String cancelerDocument,
        PartyCancelerDto canceler,
        Instant canceledAt
) {
    public ReceiverCancellationCommandDto toCommandDto() {
        String resolvedDoc = (cancelerDocument != null && !cancelerDocument.isBlank())
                ? cancelerDocument
                : (canceler == null ? null : canceler.document());
        return new ReceiverCancellationCommandDto(
                messageId,
                senderIspb,
                cancellationId,
                recurrenceId,
                requestId,
                cancellationReason,
                resolvedDoc,
                canceledAt
        );
    }
}

