package com.huntercodexs.cinegate.partnersimulator.event;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Webhook signature (spec 003): X-Signature = "sha256=" + hex(HMAC-SHA256(secret, X-Timestamp + "." + raw body)).
 * The platform (CINEGATE-PARTNER-INTEGRATION) recomputes it over the raw body it received. The same scheme signs the
 * PIX settlement notices of the bank of the payer (BANK-SIMULATOR, spec 042), checked here with {@link #isValid}.
 */
public final class WebhookSigner {

    public static final String SIGNATURE_HEADER = "X-Signature";
    public static final String TIMESTAMP_HEADER = "X-Timestamp";
    private static final String PREFIX = "sha256=";
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final Pattern TIMESTAMP = Pattern.compile("[0-9]{1,12}");

    private WebhookSigner() {
    }

    public static String sign(String secret, String timestamp, byte[] body) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalArgumentException("webhook secret is required");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            mac.update(body);
            return PREFIX + hex(mac.doFinal());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    /** True only for a well-formed timestamp and a signature that matches secret, timestamp and body. */
    public static boolean isValid(String secret, String timestamp, byte[] body, String signature) {
        if (secret == null || secret.isEmpty() || signature == null || !isTimestamp(timestamp) || body == null) {
            return false;
        }
        byte[] expected = sign(secret, timestamp, body).getBytes(StandardCharsets.UTF_8);
        byte[] received = signature.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, received);
    }

    /** True when the timestamp is within toleranceSeconds of now (both directions). */
    public static boolean isWithinWindow(String timestamp, long nowEpochSeconds, long toleranceSeconds) {
        return isTimestamp(timestamp) && Math.abs(nowEpochSeconds - Long.parseLong(timestamp)) <= toleranceSeconds;
    }

    private static boolean isTimestamp(String timestamp) {
        return timestamp != null && TIMESTAMP.matcher(timestamp).matches();
    }

    private static String hex(byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            out[i * 2] = HEX[(bytes[i] >> 4) & 0xF];
            out[i * 2 + 1] = HEX[bytes[i] & 0xF];
        }
        return new String(out);
    }
}
