package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Ticket type defined by the partner, e.g. INTEIRA, MEIA_ESTUDANTE, MEIA_IDOSO, CRIANCA, PCD.
 */
@EqualsAndHashCode
public final class TicketTypeCode {

    public static final String FORMAT = "[A-Z][A-Z_]{1,29}";
    private static final Pattern PATTERN = Pattern.compile(FORMAT);

    private final String value;

    private TicketTypeCode(String value) {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid ticket type: " + value);
        }
        this.value = value;
    }

    public static TicketTypeCode of(String value) {
        return new TicketTypeCode(value == null ? null : value.trim().toUpperCase());
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
