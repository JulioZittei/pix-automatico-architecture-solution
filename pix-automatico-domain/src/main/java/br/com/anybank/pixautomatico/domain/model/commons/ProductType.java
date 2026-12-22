package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

import java.util.Arrays;

public enum ProductType {
    PIX_AUTOMATICO,
    DDA,
    SEGURO,
    EMPRESTIMO;

    public static ProductType fromHeader(String rawHeader) {
        if (rawHeader == null || rawHeader.trim().isEmpty()) {
            throw new DomainValidationException("X-Product-Type header is required");
        }
        String normalized = rawHeader.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(type -> type.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new DomainValidationException("Unsupported product type: " + rawHeader));
    }

    public static ProductType fromCodeOrDefault(String rawCode) {
        if (rawCode == null || rawCode.trim().isEmpty()) {
            return PIX_AUTOMATICO;
        }
        return fromHeader(rawCode);
    }
}
