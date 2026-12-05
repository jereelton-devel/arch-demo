package com.huntercodexs.cinegate.users.domain;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class VerificationTokenTest {

    @Test
    public void generatedTokensAreUrlSafeAndUnique() {
        Set<String> values = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            String value = VerificationToken.generate().value();
            assertTrue(value, value.matches("[A-Za-z0-9_-]{43}"));
            values.add(value);
        }
        assertEquals(50, values.size());
    }

    @Test
    public void hashIsSha256Hex() {
        VerificationToken token = VerificationToken.of("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");
        assertTrue(token.hash().matches("[0-9a-f]{64}"));
        assertEquals(token.hash(), VerificationToken.of(token.value()).hash());
        assertNotEquals(token.hash(), VerificationToken.generate().hash());
    }

    @Test
    public void receivedTokenMustLookGenerated() {
        VerificationToken generated = VerificationToken.generate();
        assertEquals(generated.value(), VerificationToken.of(" " + generated.value() + " ").value());
        for (String invalid : new String[]{null, "", "short", generated.value() + "x", generated.value().substring(1) + "="}) {
            try {
                VerificationToken.of(invalid);
                fail("accepted " + invalid);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
    }

    @Test
    public void toStringHidesTheToken() {
        VerificationToken token = VerificationToken.generate();
        assertFalse(token.toString().contains(token.value()));
    }
}
