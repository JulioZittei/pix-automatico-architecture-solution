package br.com.anybank.pixautomatico.domain.model;

import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;

public class AuthorizationConflictException extends DomainException {

    private final RejectionReason rejectionReason;

    public AuthorizationConflictException(String message) {
        this(message, RejectionReason.AM05);
    }

    public AuthorizationConflictException(String message, RejectionReason rejectionReason) {
        super(message);
        this.rejectionReason = rejectionReason == null ? RejectionReason.AM05 : rejectionReason;
    }

    public RejectionReason rejectionReason() {
        return rejectionReason;
    }
}

