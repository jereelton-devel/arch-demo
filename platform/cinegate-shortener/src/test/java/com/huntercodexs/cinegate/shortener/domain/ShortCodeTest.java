package com.huntercodexs.cinegate.shortener.domain;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ShortCodeTest {

    @Test
    public void generatesTwelveBase62Characters() {
        for (int i = 0; i < 200; i++) {
            String code = ShortCode.generate().value();
            assertEquals(12, code.length());
            assertTrue(code, ShortCode.isValid(code));
        }
    }

    @Test
    public void usesTheWholeAlphabet() {
        Set<Character> seen = new HashSet<>();
        Random random = new Random(41);
        for (int i = 0; i < 500; i++) {
            for (char c : ShortCode.generate(random).value().toCharArray()) {
                seen.add(c);
            }
        }
        assertEquals(62, seen.size());
    }

    @Test
    public void codesDoNotRepeat() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 10000; i++) {
            assertTrue(codes.add(ShortCode.generate().value()));
        }
    }

    @Test
    public void parsesOnlyValidCodes() {
        assertEquals("Ab3dE6gH9jK2", ShortCode.of("Ab3dE6gH9jK2").value());
        for (String invalid : new String[]{null, "", "Ab3dE6gH9jK", "Ab3dE6gH9jK2x", "Ab3dE6gH9jK-", "Ab3dE6gH9jK ",
                "../../admin1"}) {
            assertFalse(String.valueOf(invalid), ShortCode.isValid(invalid));
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsAnInvalidCode() {
        ShortCode.of("not-a-code");
    }
}
