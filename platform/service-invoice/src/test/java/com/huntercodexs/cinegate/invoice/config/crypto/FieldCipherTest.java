package com.huntercodexs.cinegate.invoice.config.crypto;

import org.junit.Test;

import java.util.Base64;

import static org.junit.Assert.*;

public class FieldCipherTest {

    static final String KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
    static final String OTHER_KEY = Base64.getEncoder().encodeToString("fedcba9876543210fedcba9876543210".getBytes());

    private final FieldCipher cipher = new FieldCipher(KEY);

    @Test
    public void roundTripWithoutThePlainValueInTheStoredText() {
        String stored = cipher.encrypt("52998224725");
        assertTrue(stored.startsWith("v1:"));
        assertFalse(stored.contains("52998224725"));
        assertTrue(stored.length() <= 120);
        assertEquals("52998224725", cipher.decrypt(stored));
    }

    @Test
    public void randomIvPerValue() {
        assertNotEquals(cipher.encrypt("52998224725"), cipher.encrypt("52998224725"));
    }

    @Test
    public void nullStaysNull() {
        assertNull(cipher.encrypt(null));
        assertNull(cipher.decrypt(null));
    }

    @Test(expected = IllegalStateException.class)
    public void otherKeyCannotRead() {
        new FieldCipher(OTHER_KEY).decrypt(cipher.encrypt("52998224725"));
    }

    @Test
    public void tamperedValueIsRejected() {
        String stored = cipher.encrypt("52998224725");
        byte[] data = Base64.getDecoder().decode(stored.substring(3));
        data[data.length - 1] ^= 1;
        try {
            cipher.decrypt("v1:" + Base64.getEncoder().encodeToString(data));
            fail();
        } catch (IllegalStateException expected) {
            assertEquals("could not decrypt the value", expected.getMessage());
        }
    }

    @Test
    public void unknownFormatIsRejected() {
        for (String stored : new String[]{"52998224725", "v1:", "v1:AAAA", "v1:%%%"}) {
            try {
                cipher.decrypt(stored);
                fail(stored);
            } catch (IllegalStateException expected) {
                assertNotNull(expected.getMessage());
            }
        }
    }

    @Test
    public void keyMustBeBase64With32Bytes() {
        for (String key : new String[]{null, "", "not base64!", Base64.getEncoder().encodeToString(new byte[16])}) {
            try {
                new FieldCipher(key);
                fail(String.valueOf(key));
            } catch (IllegalStateException expected) {
                assertTrue(expected.getMessage().startsWith("invoice data key"));
            }
        }
    }
}
