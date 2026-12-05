package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

/**
 * Partner id in CINEGATE-PARTNER-INTEGRATION.
 */
@EqualsAndHashCode
public final class PartnerId {

    private final long value;

    private PartnerId(Long value) {
        if (value == null || value < 1) {
            throw new IllegalArgumentException("invalid partnerId: " + value);
        }
        this.value = value;
    }

    public static PartnerId of(Long value) {
        return new PartnerId(value);
    }

    public long value() {
        return value;
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
