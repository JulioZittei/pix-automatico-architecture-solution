package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Money(BigDecimal value) {

    private static final int SCALE = 2;
    private static final int MAX_TOTAL_DIGITS = 18;

    public Money {
        FieldValidations.requireNonNull(value, "amount", RejectionReason.CH16);
        BigDecimal normalized = value.setScale(SCALE, RoundingMode.HALF_EVEN);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainValidationException("Amount must be strictly greater than zero", RejectionReason.CH16);
        }
        if (normalized.precision() > MAX_TOTAL_DIGITS) {
            throw new DomainValidationException("Amount exceeds 18 total digits", RejectionReason.CH16);
        }
        value = normalized;
    }

    public Money add(Money other) {
        FieldValidations.requireNonNull(other, "other");
        return new Money(this.value.add(other.value));
    }

    @Override
    public String toString() {
        return value.toPlainString();
    }
}

