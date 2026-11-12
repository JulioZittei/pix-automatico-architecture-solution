package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

import java.util.Arrays;

public enum Frequency {
    WEEK,
    MNTH,
    QURT,
    MIAN,
    YEAR;

    public static Frequency fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new DomainValidationException("frequency must not be blank", RejectionReason.CH16);
        }
        return Arrays.stream(values())
                .filter(item -> item.name().equals(code.trim()))
                .findFirst()
                .orElseThrow(() -> new DomainValidationException("Invalid frequency: " + code, RejectionReason.CH16));
    }
}

