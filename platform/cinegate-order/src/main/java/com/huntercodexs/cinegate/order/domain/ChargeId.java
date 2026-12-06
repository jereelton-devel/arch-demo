package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Id of the charge in the partner system (spec 026): opaque, defined by the partner.
 */
@EqualsAndHashCode
public final class ChargeId {

    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private final String value;

    private ChargeId(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid chargeId: " + value);
        }
        this.value = value;
    }

    public static ChargeId of(String value) {
        return new ChargeId(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
