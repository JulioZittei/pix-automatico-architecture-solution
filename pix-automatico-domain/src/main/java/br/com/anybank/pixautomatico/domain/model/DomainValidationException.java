package br.com.anybank.pixautomatico.domain.model;

import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;

public class DomainValidationException extends DomainException {

    private final RejectionReason rejectionReason;

    public DomainValidationException(String message) {
        this(message, RejectionReason.CH16);
    }

    public DomainValidationException(String message, RejectionReason rejectionReason) {
        super(message);
        this.rejectionReason = rejectionReason == null ? RejectionReason.CH16 : rejectionReason;
    }

    public RejectionReason rejectionReason() {
        return rejectionReason;
    }
}

