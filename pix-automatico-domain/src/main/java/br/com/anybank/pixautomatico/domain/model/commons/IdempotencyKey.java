package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

public record IdempotencyKey(String value) {

    private static final int MAX_LENGTH = 64;

    public IdempotencyKey {
        String checked = FieldValidations.requireMaxLength(value, MAX_LENGTH, "idempotencyKey");
        value = normalizeIfComposite(checked);
    }

    public static IdempotencyKey fromComposite(String namespace, String rawKey) {
        String validNamespace = FieldValidations.requireNonBlank(namespace, "namespace");
        String validRawKey = FieldValidations.requireNonBlank(rawKey, "rawKey");
        return new IdempotencyKey(DeterministicUuid.fromCompositeKey(validNamespace, validRawKey).toString());
    }

    private static String normalizeIfComposite(String candidate) {
        if (candidate.contains("#")) {
            return DeterministicUuid.fromRawKey(candidate).toString();
        }
        return candidate;
    }

    @Override
    public String toString() {
        return value;
    }
}
