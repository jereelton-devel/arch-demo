package com.huntercodexs.archdemo.users.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Email verification token (spec 015): 32 random bytes, url-safe base64 without padding (43 chars). Only its
 * SHA-256 (hex) is stored; the token itself only travels in the email.
 */
public final class VerificationToken {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int BYTES = 32;

    private final String value;

    private VerificationToken(String value) {
        this.value = value;
    }

    public static VerificationToken generate() {
        byte[] bytes = new byte[BYTES];
        RANDOM.nextBytes(bytes);
        return new VerificationToken(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    /*A token received from the client; anything not shaped as a generated token is rejected*/
    public static VerificationToken of(String raw) {
        if (raw == null || !raw.trim().matches("[A-Za-z0-9_-]{43}")) {
            throw new IllegalArgumentException("Invalid verification token");
        }
        return new VerificationToken(raw.trim());
    }

    public String value() {
        return value;
    }

    public String hash() {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /*Never log the token*/
    @Override
    public String toString() {
        return "VerificationToken[***]";
    }
}
