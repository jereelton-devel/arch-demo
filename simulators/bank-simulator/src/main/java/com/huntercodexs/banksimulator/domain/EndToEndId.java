package com.huntercodexs.banksimulator.domain;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Id of a PIX transfer, in the shape of the real one: "E" + ISPB of the bank (8 digits, 99999999 = simulated) +
 * date and time (yyyyMMddHHmm) + 11 random characters = 32 characters.
 */
public final class EndToEndId {

    static final String ISPB = "99999999";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    private static final char[] CHARS = "abcdefghijklmnopqrstuvwxyz0123456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private EndToEndId() {
    }

    public static String next(LocalDateTime now) {
        StringBuilder id = new StringBuilder("E").append(ISPB).append(TIME.format(now));
        for (int i = 0; i < 11; i++) {
            id.append(CHARS[RANDOM.nextInt(CHARS.length)]);
        }
        return id.toString();
    }
}
