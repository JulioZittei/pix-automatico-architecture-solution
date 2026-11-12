package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

public record AuthorizationResponseInboundPayload(
        String messageId,
        String senderIspb,
        String statusInformationId,
        String originalMessageReferenceId,
        String recurrenceId,
        Boolean accepted,
        String rejectionReason
) {
}
