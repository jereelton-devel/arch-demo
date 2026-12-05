package com.huntercodexs.cinegate.partnersimulator.event;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

/**
 * Reference values computed independently (Python hmac/hashlib). CINEGATE-PARTNER-INTEGRATION must accept the same.
 */
public class WebhookSignerTest {

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void knownVectors() {
        assertEquals("sha256=bbedf2002f48d2506ce49aca5010591312628427e77acfeeb9b5343a3f6730cb",
                WebhookSigner.sign("cine-demo-webhook-secret-0001", "1764763200",
                        bytes("{\"eventId\":\"e1\",\"type\":\"SEATS_CHANGED\"}")));
        assertEquals("sha256=3ff4d3cc115b639a16dc5b217aa5c89be41d1e4b54efc356d63d0cd2a65b30f1",
                WebhookSigner.sign("key", "1", bytes("The quick brown fox jumps over the lazy dog")));
    }

    @Test
    public void timestampAndBodyAreSigned() {
        String base = WebhookSigner.sign("s", "100", bytes("{}"));
        assertNotEquals(base, WebhookSigner.sign("s", "101", bytes("{}")));
        assertNotEquals(base, WebhookSigner.sign("s", "100", bytes("{ }")));
        assertNotEquals(base, WebhookSigner.sign("t", "100", bytes("{}")));
    }

    @Test(expected = IllegalArgumentException.class)
    public void secretIsRequired() {
        WebhookSigner.sign("", "1", bytes("{}"));
    }
}
