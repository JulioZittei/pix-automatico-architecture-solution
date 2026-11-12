package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

import java.math.BigDecimal;

public record AmountPolicy(Money fixedAmount, Money maximumAmountFloor) {

    public AmountPolicy {
        if (fixedAmount != null && maximumAmountFloor != null) {
            throw new DomainValidationException(
                    "amount and maximumAmountFloor are mutually exclusive",
                    RejectionReason.CH16
            );
        }
    }

    public boolean hasFixedAmount() {
        return fixedAmount != null;
    }

    public boolean hasMaximumAmountFloor() {
        return maximumAmountFloor != null;
    }

    public BigDecimal fixedAmountValue() {
        return fixedAmount == null ? null : fixedAmount.value();
    }

    public BigDecimal maximumAmountFloorValue() {
        return maximumAmountFloor == null ? null : maximumAmountFloor.value();
    }
}

