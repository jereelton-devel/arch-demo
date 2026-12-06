package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

/**
 * User id in CINEGATE-USERS: its public id (UUID, spec 025), never the AUTO_INCREMENT id of the other service.
 */
@EqualsAndHashCode
public final class UserId {

    private final String value;

    private UserId(String value) {
        if (!PublicId.isValid(value)) {
            throw new IllegalArgumentException("invalid userId: " + value);
        }
        this.value = value;
    }

    public static UserId of(String value) {
        return new UserId(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
