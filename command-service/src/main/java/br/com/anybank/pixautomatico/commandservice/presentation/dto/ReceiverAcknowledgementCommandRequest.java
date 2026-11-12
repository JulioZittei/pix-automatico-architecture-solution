package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.AcknowledgeAuthorizationInput;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ReceiverAcknowledgementCommandRequest(
        @NotBlank @Pattern(regexp = CommandValidationPatterns.MESSAGE_ID) String messageId,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.ISPB) String senderIspb,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.STATUS_INFORMATION_ID) String statusInformationId,
        String originalMessageReferenceId,
        @NotBlank @Pattern(regexp = CommandValidationPatterns.RECURRENCE_ID) String recurrenceId,
        @NotNull Boolean accepted,
        String rejectionReason
) {
    public AcknowledgeAuthorizationInput toInput() {
        return new AcknowledgeAuthorizationInput(
                messageId,
                senderIspb,
                statusInformationId,
                originalMessageReferenceId,
                recurrenceId,
                accepted,
                rejectionReason
        );
    }
}

