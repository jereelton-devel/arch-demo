package com.huntercodexs.archdemo.partnersimulator.event;

import org.junit.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class PlatformTokenProviderTest {

    private static final String URL = "http://router/oauth/token";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    private static String tokenJson(String token) {
        return "{\"access_token\":\"" + token + "\",\"token_type\":\"bearer\",\"expires_in\":3600}";
    }

    @Test
    public void requestsClientCredentialsAndCachesUntilShortlyBeforeExpiry() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        AtomicReference<Instant> now = new AtomicReference<>(NOW);
        Clock clock = new Clock() {
            public ZoneOffset getZone() { return ZoneOffset.UTC; }
            public Clock withZone(java.time.ZoneId zone) { return this; }
            public Instant instant() { return now.get(); }
        };
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                /*base64("partner:secret")*/
                .andExpect(header("Authorization", "Basic cGFydG5lcjpzZWNyZXQ="))
                .andExpect(content().string("grant_type=client_credentials"))
                .andRespond(withSuccess(tokenJson("tk-1"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(tokenJson("tk-2"), MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withSuccess(tokenJson("tk-3"), MediaType.APPLICATION_JSON));

        PlatformTokenProvider provider = new PlatformTokenProvider(restTemplate, clock, URL, "partner", "secret");
        assertEquals("tk-1", provider.token());
        now.set(NOW.plusSeconds(3600 - PlatformTokenProvider.EXPIRY_MARGIN_SECONDS - 1));
        assertEquals("tk-1", provider.token());
        now.set(NOW.plusSeconds(3600 - PlatformTokenProvider.EXPIRY_MARGIN_SECONDS));
        assertEquals("tk-2", provider.token());
        provider.invalidate();
        assertEquals("tk-3", provider.token());
        server.verify();
    }
}
