package com.huntercodexs.cinegate.invoice.domain;

import lombok.EqualsAndHashCode;

/**
 * Order id in CINEGATE-ORDER: its public id (UUID, spec 025).
 */
@EqualsAndHashCode
public final class OrderId {

    private final String value;

    private OrderId(String value) {
        if (!PublicId.isValid(value)) {
            throw new IllegalArgumentException("invalid orderId: " + value);
        }
        this.value = value;
    }

    public static OrderId of(String value) {
        return new OrderId(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
