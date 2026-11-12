package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

public enum RecurrenceType {
    RCUR;

    public static RecurrenceType fromCode(String code) {
        if (!"RCUR".equals(code)) {
            throw new DomainValidationException("recurrenceType must be RCUR", RejectionReason.CH16);
        }
        return RCUR;
    }
}

