package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

/**
 * Payment id in CINEGATE-PAYMENT: its public id (UUID, spec 025), never the AUTO_INCREMENT id of the other service.
 */
@EqualsAndHashCode
public final class PaymentId {

    private final String value;

    private PaymentId(String value) {
        if (!PublicId.isValid(value)) {
            throw new IllegalArgumentException("invalid paymentId: " + value);
        }
        this.value = value;
    }

    public static PaymentId of(String value) {
        return new PaymentId(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
