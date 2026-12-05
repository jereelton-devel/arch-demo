package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Retry-safe key of an order: sent by the client (header Idempotency-Key) or generated. It is also the
 * Idempotency-Key of the seat reservation in the partner, so a retried reservation does not hold seats twice.
 */
@EqualsAndHashCode
public final class OrderKey {

    public static final String HEADER = "Idempotency-Key";
    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private final String value;

    private OrderKey(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid " + HEADER);
        }
        this.value = value;
    }

    public static OrderKey of(String value) {
        return new OrderKey(value);
    }

    public static OrderKey generate() {
        return new OrderKey(UUID.randomUUID().toString());
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
