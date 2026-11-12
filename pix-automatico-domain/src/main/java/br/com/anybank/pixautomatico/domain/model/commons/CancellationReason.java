package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

import java.util.Arrays;

public enum CancellationReason {
    ACCL,
    CPCL,
    DCSD,
    ERSL,
    FRUD,
    NRES,
    OTHS,
    PCFD,
    SJUD,
    SLCR,
    SLDB;

    public boolean isAllowedForPayer() {
        return this != SLCR;
    }

    public static CancellationReason fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new DomainValidationException("cancellationReason must not be blank");
        }
        return Arrays.stream(values())
                .filter(item -> item.name().equals(code.trim()))
                .findFirst()
                .orElseThrow(() -> new DomainValidationException("Invalid cancellationReason: " + code));
    }
}

