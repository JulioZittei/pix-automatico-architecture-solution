package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record StatusInformationId(String value) {

    private static final Pattern PATTERN = Pattern.compile(
            "^IS[0-9A-Z]{8}[0-9]{4}(0[1-9]|1[0-2])(0[1-9]|[12][0-9]|3[01])[a-zA-Z0-9]{11}$"
    );
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    public StatusInformationId {
        value = FieldValidations.requirePattern(value, PATTERN, "statusInformationId", RejectionReason.CH16);
    }

    public static StatusInformationId generate(Ispb senderIspb, Instant timestamp) {
        Objects.requireNonNull(senderIspb, "senderIspb must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 11);
        return new StatusInformationId("IS" + senderIspb.value() + DATE_FORMAT.format(timestamp) + suffix);
    }

    @Override
    public String toString() {
        return value;
    }
}

