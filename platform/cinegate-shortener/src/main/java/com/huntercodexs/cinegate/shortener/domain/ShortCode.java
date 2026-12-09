package com.huntercodexs.cinegate.shortener.domain;

import lombok.EqualsAndHashCode;

import java.security.SecureRandom;
import java.util.Random;
import java.util.regex.Pattern;

/**
 * Code of a short link (spec 041, R2): 12 base62 characters ({@code [0-9A-Za-z]}, about 71 bits) drawn with
 * {@link SecureRandom}. The code is the public id of the link (spec 025) and must be unpredictable, because the target
 * may carry a secret (e.g. the e-mail verification token).
 */
@EqualsAndHashCode
public final class ShortCode {

    public static final int LENGTH = 12;
    public static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    /** For path variables: {@code {code:" + ShortCode.PATTERN + "}}. */
    public static final String PATTERN = "[0-9A-Za-z]{" + LENGTH + "}";

    private static final Pattern VALID = Pattern.compile(PATTERN);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String value;

    private ShortCode(String value) {
        this.value = value;
    }

    public static ShortCode generate() {
        return generate(RANDOM);
    }

    static ShortCode generate(Random random) {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return new ShortCode(code.toString());
    }

    /** Parses a received code; anything else than 12 base62 characters raises {@link IllegalArgumentException}. */
    public static ShortCode of(String value) {
        if (!isValid(value)) {
            throw new IllegalArgumentException("invalid short code");
        }
        return new ShortCode(value);
    }

    public static boolean isValid(String value) {
        return value != null && VALID.matcher(value).matches();
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
