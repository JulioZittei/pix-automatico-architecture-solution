package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CancelAuthorizationRequest(
        @NotBlank @Pattern(regexp = RequestValidationPatterns.PAYER_CANCELLATION_REASON) String cancellationReason,
        @Pattern(regexp = RequestValidationPatterns.CPF_OR_CNPJ) String cancelerDocument,
        @Valid PartyCancelerDto canceler
) {
    public CancelAuthorizationRequest(String cancellationReason, String cancelerDocument) {
        this(cancellationReason, cancelerDocument, null);
    }

    @JsonIgnore
    @AssertTrue(message = "cancelerDocument or canceler.document must be provided")
    public boolean isCancelerProvided() {
        return (cancelerDocument != null && !cancelerDocument.isBlank()) || canceler != null;
    }

    public CancelAuthorizationRequest normalized() {
        if (cancelerDocument != null && !cancelerDocument.isBlank()) {
            return new CancelAuthorizationRequest(cancellationReason, cancelerDocument, null);
        }
        String nestedDoc = canceler == null ? null : canceler.document();
        return new CancelAuthorizationRequest(cancellationReason, nestedDoc, null);
    }
}
