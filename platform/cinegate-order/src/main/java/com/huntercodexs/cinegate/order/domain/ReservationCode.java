package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Seat reservation identifier given by the partner system (through CINEGATE-PARTNER-INTEGRATION).
 */
@EqualsAndHashCode
public final class ReservationCode {

    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private final String value;

    private ReservationCode(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid reservation code: " + value);
        }
        this.value = value;
    }

    public static ReservationCode of(String value) {
        return new ReservationCode(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
