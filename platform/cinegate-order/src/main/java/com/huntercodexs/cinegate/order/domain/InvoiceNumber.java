package com.huntercodexs.cinegate.order.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Number of the invoice of the tickets, issued by the partner (spec 026, D1).
 */
@EqualsAndHashCode
public final class InvoiceNumber {

    private static final Pattern FORMAT = Pattern.compile("[A-Z0-9-]{4,30}");

    private final String value;

    private InvoiceNumber(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid invoice number: " + value);
        }
        this.value = value;
    }

    public static InvoiceNumber of(String value) {
        return new InvoiceNumber(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
