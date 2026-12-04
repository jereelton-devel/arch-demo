package com.huntercodexs.archdemo.partnerintegration.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Retry-safe key of an operation (header Idempotency-Key): repeating the call with the same key has no new effect.
 */
@EqualsAndHashCode
public final class IdempotencyKey {

    public static final String HEADER = "Idempotency-Key";
    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private final String value;

    private IdempotencyKey(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid " + HEADER);
        }
        this.value = value;
    }

    public static IdempotencyKey of(String value) {
        return new IdempotencyKey(value);
    }

    /** null when the header was not sent. */
    public static IdempotencyKey fromHeader(String header) {
        return header == null ? null : new IdempotencyKey(header);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
