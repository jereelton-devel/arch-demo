package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

/**
 * User id in CINEGATE-USERS.
 */
@EqualsAndHashCode
public final class UserId {

    private final long value;

    private UserId(Long value) {
        if (value == null || value < 1) {
            throw new IllegalArgumentException("invalid userId: " + value);
        }
        this.value = value;
    }

    public static UserId of(Long value) {
        return new UserId(value);
    }

    public long value() {
        return value;
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
