package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.regex.Pattern;

public record RecurrenceId(String value) {

    private static final Pattern PATTERN = Pattern.compile(
            "^[RC][RN][0-9A-Z]{8}[0-9]{4}(0[1-9]|1[0-2])(0[1-9]|[12][0-9]|3[01])[a-zA-Z0-9]{11}$"
    );

    public RecurrenceId {
        value = FieldValidations.requirePattern(value, PATTERN, "recurrenceId", RejectionReason.CH16);
    }

    @Override
    public String toString() {
        return value;
    }
}

