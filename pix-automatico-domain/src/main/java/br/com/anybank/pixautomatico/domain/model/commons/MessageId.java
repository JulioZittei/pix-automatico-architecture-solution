package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record MessageId(String value) {

    private static final Pattern PATTERN = Pattern.compile("^M[0-9A-Z]{8}[a-zA-Z0-9]{23}$");

    public MessageId {
        value = FieldValidations.requirePattern(value, PATTERN, "messageId", RejectionReason.CH16);
    }

    public static MessageId generate(Ispb senderIspb) {
        Objects.requireNonNull(senderIspb, "senderIspb must not be null");
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 23);
        return new MessageId("M" + senderIspb.value() + suffix);
    }

    @Override
    public String toString() {
        return value;
    }
}

