package br.com.anybank.pixautomatico.domain.model;

import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;

import java.util.regex.Pattern;

public final class FieldValidations {

    private FieldValidations() {
    }

    public static <T> T requireNonNull(T value, String fieldName) {
        return requireNonNull(value, fieldName, RejectionReason.CH16);
    }

    public static <T> T requireNonNull(T value, String fieldName, RejectionReason reason) {
        if (value == null) {
            throw new DomainValidationException(fieldName + " must not be null", reason);
        }
        return value;
    }

    public static String requireNonBlank(String value, String fieldName) {
        return requireNonBlank(value, fieldName, RejectionReason.CH16);
    }

    public static String requireNonBlank(String value, String fieldName, RejectionReason reason) {
        requireNonNull(value, fieldName, reason);
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new DomainValidationException(fieldName + " must not be blank", reason);
        }
        return trimmed;
    }

    public static String requireMaxLength(String value, int maxLength, String fieldName) {
        String nonBlank = requireNonBlank(value, fieldName);
        if (nonBlank.length() > maxLength) {
            throw new DomainValidationException(fieldName + " must not exceed " + maxLength + " characters");
        }
        return nonBlank;
    }

    public static String requirePattern(String value, Pattern pattern, String fieldName, RejectionReason reason) {
        String nonBlank = requireNonBlank(value, fieldName, reason);
        if (!pattern.matcher(nonBlank).matches()) {
            throw new DomainValidationException(fieldName + " has invalid format: " + nonBlank, reason);
        }
        return nonBlank;
    }
}

