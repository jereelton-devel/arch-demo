package com.huntercodexs.cinegate.partnerintegration.webhook;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

/**
 * Same reference vectors as the WebhookSignerTest of CINEGATE-PARTNER-SIMULATOR (computed with Python hmac/hashlib):
 * what the partner signs, the platform accepts.
 */
public class WebhookSignatureVerifierTest {

    private static final String SECRET = "cine-demo-webhook-secret-0001";
    private static final String TIMESTAMP = "1764763200";
    private static final byte[] BODY = "{\"eventId\":\"e1\",\"type\":\"SEATS_CHANGED\"}".getBytes(StandardCharsets.UTF_8);
    private static final String SIGNATURE = "sha256=bbedf2002f48d2506ce49aca5010591312628427e77acfeeb9b5343a3f6730cb";

    @Test
    public void knownVectors() {
        assertEquals(SIGNATURE, WebhookSignatureVerifier.sign(SECRET, TIMESTAMP, BODY));
        assertEquals("sha256=3ff4d3cc115b639a16dc5b217aa5c89be41d1e4b54efc356d63d0cd2a65b30f1",
                WebhookSignatureVerifier.sign("key", "1",
                        "The quick brown fox jumps over the lazy dog".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void acceptsTheSignatureOfThePartner() {
        assertTrue(WebhookSignatureVerifier.isValid(SECRET, TIMESTAMP, BODY, SIGNATURE));
        assertTrue(WebhookSignatureVerifier.isValid(SECRET, TIMESTAMP, BODY, SIGNATURE.toUpperCase().replace("SHA256=", "sha256=")));
    }

    @Test
    public void rejectsAnyChange() {
        assertFalse(WebhookSignatureVerifier.isValid("other-secret", TIMESTAMP, BODY, SIGNATURE));
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, "1764763201", BODY, SIGNATURE));
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, TIMESTAMP,
                "{\"eventId\":\"e1\",\"type\":\"SEATS_CHANGED\" }".getBytes(StandardCharsets.UTF_8), SIGNATURE));
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, TIMESTAMP, BODY, SIGNATURE.substring("sha256=".length())));
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, TIMESTAMP, BODY, SIGNATURE.substring(0, SIGNATURE.length() - 1)));
    }

    @Test
    public void rejectsMissingValues() {
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, TIMESTAMP, BODY, null));
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, null, BODY, SIGNATURE));
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, "12a", BODY, SIGNATURE));
        assertFalse(WebhookSignatureVerifier.isValid("", TIMESTAMP, BODY, SIGNATURE));
        assertFalse(WebhookSignatureVerifier.isValid(SECRET, TIMESTAMP, null, SIGNATURE));
    }

    @Test
    public void timeWindowInBothDirections() {
        long now = 1_764_763_200L;
        assertTrue(WebhookSignatureVerifier.isWithinWindow(String.valueOf(now - 300), now, 300));
        assertTrue(WebhookSignatureVerifier.isWithinWindow(String.valueOf(now + 300), now, 300));
        assertFalse(WebhookSignatureVerifier.isWithinWindow(String.valueOf(now - 301), now, 300));
        assertFalse(WebhookSignatureVerifier.isWithinWindow(String.valueOf(now + 301), now, 300));
        assertFalse(WebhookSignatureVerifier.isWithinWindow("x", now, 300));
    }
}
