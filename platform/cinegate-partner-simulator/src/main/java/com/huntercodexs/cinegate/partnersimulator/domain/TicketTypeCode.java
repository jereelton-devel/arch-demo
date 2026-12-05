package com.huntercodexs.cinegate.partnersimulator.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Ticket type defined by the partner, e.g. INTEIRA, MEIA_ESTUDANTE, MEIA_IDOSO, CRIANCA, PCD.
 */
@EqualsAndHashCode
public final class TicketTypeCode {

    private static final Pattern FORMAT = Pattern.compile("[A-Z][A-Z_]{1,29}");

    private final String value;

    private TicketTypeCode(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid ticket type: " + value);
        }
        this.value = value;
    }

    public static TicketTypeCode of(String value) {
        return new TicketTypeCode(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
