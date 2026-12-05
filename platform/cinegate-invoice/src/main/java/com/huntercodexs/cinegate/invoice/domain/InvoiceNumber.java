package com.huntercodexs.cinegate.invoice.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Number given by the invoice issuer (e.g. "SIM-2026-7F3A9C21").
 */
@EqualsAndHashCode
public final class InvoiceNumber {

    public static final String FORMAT = "[A-Z0-9-]{4,30}";
    private static final Pattern PATTERN = Pattern.compile(FORMAT);

    private final String value;

    private InvoiceNumber(String value) {
        if (value == null || !PATTERN.matcher(value).matches()) {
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
