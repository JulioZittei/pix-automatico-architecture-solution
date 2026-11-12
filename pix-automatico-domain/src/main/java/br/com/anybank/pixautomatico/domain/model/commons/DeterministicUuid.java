package br.com.anybank.pixautomatico.domain.model.commons;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

public final class DeterministicUuid {

    private DeterministicUuid() {
    }

    public static UUID fromRecurrenceId(RecurrenceId recurrenceId) {
        Objects.requireNonNull(recurrenceId, "recurrenceId must not be null");
        return UUID.nameUUIDFromBytes(recurrenceId.value().getBytes(StandardCharsets.UTF_8));
    }

    public static UUID fromPayerAccount(PayerAccount payerAccount) {
        Objects.requireNonNull(payerAccount, "payerAccount must not be null");
        String canonical = payerAccount.normalizedKey();
        return UUID.nameUUIDFromBytes(canonical.getBytes(StandardCharsets.UTF_8));
    }

    public static UUID fromRawKey(String rawKey) {
        Objects.requireNonNull(rawKey, "rawKey must not be null");
        return UUID.nameUUIDFromBytes(rawKey.trim().getBytes(StandardCharsets.UTF_8));
    }

    public static UUID fromCompositeKey(String namespace, String rawKey) {
        Objects.requireNonNull(namespace, "namespace must not be null");
        Objects.requireNonNull(rawKey, "rawKey must not be null");
        String composite = namespace.trim() + "#" + rawKey.trim();
        return UUID.nameUUIDFromBytes(composite.getBytes(StandardCharsets.UTF_8));
    }
}

