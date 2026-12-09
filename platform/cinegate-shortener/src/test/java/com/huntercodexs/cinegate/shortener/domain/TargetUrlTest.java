package com.huntercodexs.cinegate.shortener.domain;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class TargetUrlTest {

    private static final List<String> ALLOWED = Arrays.asList("http://localhost:4200", "https://app.cinegate.com");

    @Test
    public void acceptsUrlsOfTheAllowedOrigins() {
        String verify = "http://localhost:4200/account/verify?token=abc_DEF-123";
        assertEquals(verify, TargetUrl.of(verify, ALLOWED).value());
        TargetUrl.of("HTTP://LOCALHOST:4200/x", ALLOWED);
        TargetUrl.of("https://app.cinegate.com:443/orders/1#top", ALLOWED);
        TargetUrl.of("https://app.cinegate.com", ALLOWED);
    }

    @Test
    public void normalizesTheOrigin() {
        assertEquals("http://localhost:4200", TargetUrl.originOf("HTTP://LocalHost:4200/a?b=c"));
        assertEquals("https://app.cinegate.com", TargetUrl.originOf("https://app.cinegate.com:443/"));
        assertEquals("http://example.com", TargetUrl.originOf("http://example.com:80"));
        assertEquals("http://example.com:8080", TargetUrl.originOf("http://example.com:8080/"));
    }

    @Test
    public void rejectsOpenRedirectsAndInvalidUrls() {
        String tooLong = "http://localhost:4200/" + new String(new char[TargetUrl.MAX_LENGTH]).replace('\0', 'a');
        for (String invalid : new String[]{null, "", tooLong,
                "http://evil.com/account/verify",                 // other origin
                "http://localhost:4201/",                         // other port
                "https://localhost:4200/",                        // other scheme
                "http://localhost:4200@evil.com/",                // credentials trick: the host is evil.com
                "http://user:pass@localhost:4200/",               // credentials
                "javascript:alert(1)", "ftp://localhost:4200/", "//localhost:4200/x", "/account/verify",
                "http://localhost:4200/a b", " http://localhost:4200/", "http://evil.com\\@localhost:4200/"}) {
            try {
                TargetUrl.of(invalid, ALLOWED);
                fail("accepted: " + invalid);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
    }
}
