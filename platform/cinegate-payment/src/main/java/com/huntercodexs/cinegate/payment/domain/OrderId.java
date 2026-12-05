package com.huntercodexs.cinegate.payment.domain;

import lombok.EqualsAndHashCode;

/**
 * Order id in CINEGATE-ORDER.
 */
@EqualsAndHashCode
public final class OrderId {

    private final long value;

    private OrderId(Long value) {
        if (value == null || value < 1) {
            throw new IllegalArgumentException("invalid orderId: " + value);
        }
        this.value = value;
    }

    public static OrderId of(Long value) {
        return new OrderId(value);
    }

    public long value() {
        return value;
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
