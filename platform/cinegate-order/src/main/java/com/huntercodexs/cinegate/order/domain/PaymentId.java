package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

/**
 * Payment id in CINEGATE-PAYMENT.
 */
@EqualsAndHashCode
public final class PaymentId {

    private final long value;

    private PaymentId(Long value) {
        if (value == null || value < 1) {
            throw new IllegalArgumentException("invalid paymentId: " + value);
        }
        this.value = value;
    }

    public static PaymentId of(Long value) {
        return new PaymentId(value);
    }

    public long value() {
        return value;
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
