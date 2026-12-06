package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

/**
 * Partner id in CINEGATE-PARTNER-INTEGRATION: its public id (UUID, spec 025), never the AUTO_INCREMENT id of the other service.
 */
@EqualsAndHashCode
public final class PartnerId {

    private final String value;

    private PartnerId(String value) {
        if (!PublicId.isValid(value)) {
            throw new IllegalArgumentException("invalid partnerId: " + value);
        }
        this.value = value;
    }

    public static PartnerId of(String value) {
        return new PartnerId(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
