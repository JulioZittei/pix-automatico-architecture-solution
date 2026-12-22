package br.com.anybank.pixautomatico.commandservice.presentation.dto;

import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByReceiverInput;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ReceiverCancellationCommandRequest(
        String messageId,
        String senderIspb,
        @NotBlank @Size(max = 64) String cancellationId,
        @NotBlank String recurrenceId,
        String requestId,
        String cancellationReason,
        String cancelerDocument,
        Instant canceledAt
) {
    public CancelAuthorizationByReceiverInput toInput() {
        return new CancelAuthorizationByReceiverInput(
                messageId,
                senderIspb,
                cancellationId,
                recurrenceId,
                requestId,
                cancellationReason,
                cancelerDocument,
                canceledAt
        );
    }
}

