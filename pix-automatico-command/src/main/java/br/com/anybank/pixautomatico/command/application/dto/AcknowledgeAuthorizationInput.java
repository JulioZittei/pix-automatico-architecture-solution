package br.com.anybank.pixautomatico.command.application.dto;

public record AcknowledgeAuthorizationInput(
        String messageId,
        String senderIspb,
        String statusInformationId,
        String originalMessageReferenceId,
        String recurrenceId,
        Boolean accepted,
        String rejectionReason
) {
}
