package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.regex.Pattern;

public record RecurrenceId(String value) {

    private static final Pattern GENERIC_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");
    private static final Pattern BACEN_PIX_PATTERN = Pattern.compile(
            "^[RC][RN][0-9A-Z]{8}[0-9]{4}(0[1-9]|1[0-2])(0[1-9]|[12][0-9]|3[01])[a-zA-Z0-9]{11}$"
    );

    public RecurrenceId {
        value = FieldValidations.requirePattern(value, GENERIC_PATTERN, "recurrenceId", RejectionReason.CH16);
    }

    public static RecurrenceId forPixAutomatico(String rawValue) {
        String validated = FieldValidations.requirePattern(rawValue, BACEN_PIX_PATTERN, "recurrenceId", RejectionReason.CH16);
        return new RecurrenceId(validated);
    }

    public boolean isBacenPixFormat() {
        return BACEN_PIX_PATTERN.matcher(value).matches();
    }

    @Override
    public String toString() {
        return value;
    }
}
