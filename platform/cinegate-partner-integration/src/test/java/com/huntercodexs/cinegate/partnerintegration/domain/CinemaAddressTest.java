package com.huntercodexs.cinegate.partnerintegration.domain;

import org.junit.Test;

import static org.junit.Assert.*;

public class CinemaAddressTest {

    private static CinemaAddress paulista() {
        return new CinemaAddress("01310100", " Avenida Paulista ", "1000", "Bela Vista", "São Paulo", "sp");
    }

    @Test
    public void normalizesPostalCodeAndState() {
        CinemaAddress address = paulista();
        assertEquals("01310-100", address.getPostalCode());
        assertEquals("SP", address.getState());
        assertEquals("Avenida Paulista", address.getStreet());
    }

    @Test
    public void matchesTheCityIgnoringCaseAndAccents() {
        assertTrue(paulista().isIn("sao paulo", "SP"));
        assertTrue(paulista().isIn(null, "sp"));
        assertTrue(paulista().isIn("SÃO PAULO", null));
        assertFalse(paulista().isIn("Campinas", "SP"));
        assertFalse(paulista().isIn("Sao Paulo", "RJ"));
    }

    @Test
    public void rejectsInvalidParts() {
        String[][] invalid = {
                {"0131010", "R", "1", "B", "C", "SP"},
                {"01310-100", "R", "1", "B", "C", "S"},
                {"01310-100", "R", "1", "B", "C", "S1"},
                {"01310-100", " ", "1", "B", "C", "SP"},
                {"01310-100", "R", "1", "B", null, "SP"}};
        for (String[] parts : invalid) {
            try {
                new CinemaAddress(parts[0], parts[1], parts[2], parts[3], parts[4], parts[5]);
                fail(String.join("|", parts[0], parts[5]));
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
    }

    @Test
    public void mediaUrlKeepsOnlyAbsoluteHttpAddresses() {
        assertEquals("https://cdn.example.com/p.png", MediaUrl.sanitize(" https://cdn.example.com/p.png "));
        assertNull(MediaUrl.sanitize("javascript:alert(1)"));
        assertNull(MediaUrl.sanitize("data:image/png;base64,AAAA"));
        assertNull(MediaUrl.sanitize("/media/p.png"));
        assertNull(MediaUrl.sanitize("http://a b/c"));
        assertNull(MediaUrl.sanitize(""));
        assertNull(MediaUrl.sanitize(null));
        StringBuilder tooLong = new StringBuilder("http://h/");
        while (tooLong.length() <= MediaUrl.MAX_LENGTH) {
            tooLong.append('a');
        }
        assertNull(MediaUrl.sanitize(tooLong.toString()));
    }
}
