package com.huntercodexs.cinegate.payment.domain;

import lombok.EqualsAndHashCode;

import java.util.regex.Pattern;

/**
 * Token of a card tokenized by the acquirer (e.g. "tok_visa"). Used only for the charge: it is never stored nor
 * returned.
 */
@EqualsAndHashCode
public final class CardToken {

    public static final String FORMAT = "tok_[a-z0-9_]{3,40}";
    private static final Pattern PATTERN = Pattern.compile(FORMAT);

    private final String value;

    private CardToken(String value) {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid cardToken");
        }
        this.value = value;
    }

    public static CardToken of(String value) {
        return new CardToken(value);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return "tok_***";
    }
}
