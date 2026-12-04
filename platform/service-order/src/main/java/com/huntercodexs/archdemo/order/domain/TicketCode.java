package com.huntercodexs.archdemo.order.domain;

import lombok.EqualsAndHashCode;

import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * Code of one ticket (one seat of a paid order), e.g. "TKT-7Q2M9XK4PA". Random and hard to guess: it is what the
 * customer shows at the cinema.
 */
@EqualsAndHashCode
public final class TicketCode {

    private static final Pattern FORMAT = Pattern.compile("TKT-[A-Z0-9]{10}");
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String value;

    private TicketCode(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("invalid ticket code: " + value);
        }
        this.value = value;
    }

    public static TicketCode of(String value) {
        return new TicketCode(value);
    }

    public static TicketCode random() {
        StringBuilder code = new StringBuilder("TKT-");
        for (int i = 0; i < 10; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return new TicketCode(code.toString());
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
