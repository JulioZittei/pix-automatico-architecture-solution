package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.regex.Pattern;

public record Ispb(String value) {

    private static final Pattern PATTERN = Pattern.compile("^[0-9A-Z]{8}$");

    public Ispb {
        value = FieldValidations.requirePattern(value, PATTERN, "ispb", RejectionReason.CH16);
    }

    @Override
    public String toString() {
        return value;
    }
}

