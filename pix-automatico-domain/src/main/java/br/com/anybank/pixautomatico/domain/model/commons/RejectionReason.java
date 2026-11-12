package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

import java.util.Arrays;

public enum RejectionReason {
    AC01,
    AC04,
    AC06,
    AM05,
    AP01,
    AP02,
    AP03,
    AP04,
    AP05,
    AP06,
    AP07,
    AP08,
    AP09,
    AP10,
    AP11,
    AP12,
    AP13,
    AP14,
    AP15,
    CH16,
    MD01,
    MD20,
    SA01;

    public boolean isAllowedForUserRejection() {
        return this == AP13 || this == AP14;
    }

    public static RejectionReason fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new DomainValidationException("rejectionReason must not be blank");
        }
        return Arrays.stream(values())
                .filter(item -> item.name().equals(code.trim()))
                .findFirst()
                .orElseThrow(() -> new DomainValidationException("Invalid rejectionReason: " + code));
    }
}

