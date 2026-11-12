package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.regex.Pattern;

public record MunicipalityCode(String value) {

    private static final Pattern PATTERN = Pattern.compile("^[0-9]{7}$");
    public static final MunicipalityCode UNKNOWN = new MunicipalityCode("0000000");

    public MunicipalityCode {
        value = FieldValidations.requirePattern(value, PATTERN, "payerMunicipalityCode", RejectionReason.CH16);
    }

    public static MunicipalityCode ofNullable(String candidate) {
        if (candidate == null || candidate.trim().isEmpty()) {
            return UNKNOWN;
        }
        return new MunicipalityCode(candidate);
    }

    @Override
    public String toString() {
        return value;
    }
}

