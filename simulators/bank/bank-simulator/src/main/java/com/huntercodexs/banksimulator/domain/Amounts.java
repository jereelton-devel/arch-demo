package com.huntercodexs.banksimulator.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money of the accounts: reais with two decimals, never negative in a movement. */
public final class Amounts {

    private Amounts() {
    }

    /** The amount of a movement: positive, at most two decimals (otherwise IllegalArgumentException). */
    public static BigDecimal of(BigDecimal value) {
        if (value == null || value.signum() <= 0 || value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("amount must be positive with at most two decimals");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }
}
