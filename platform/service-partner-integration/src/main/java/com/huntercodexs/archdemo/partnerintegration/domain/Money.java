package com.huntercodexs.archdemo.partnerintegration.domain;

import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Amount in BRL with 2 decimal places. Never negative.
 */
@EqualsAndHashCode
public final class Money {

    private final BigDecimal amount;

    private Money(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("invalid amount: " + amount);
        }
        this.amount = amount.setScale(2, RoundingMode.HALF_EVEN);
    }

    public static Money of(BigDecimal amount) {
        return new Money(amount);
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public BigDecimal amount() {
        return amount;
    }

    @Override
    public String toString() {
        return "BRL " + amount.toPlainString();
    }
}
