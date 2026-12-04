package com.huntercodexs.archdemo.partnerintegration.config.router;

import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class InternalTokenProviderTest {

    private static final String TOKEN_URL = "http://router/oauth/token";

    private RestTemplate restTemplate;
    private MockRestServiceServer server;
    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-03T12:00:00Z"));
    private InternalTokenProvider provider;

    @Before
    public void setUp() {
        restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now.get(); }
        };
        provider = new InternalTokenProvider(restTemplate, clock, TOKEN_URL, "arch_demo_internal", "secret",
                "SYS-INTERNAL");
    }

    private void expectToken(String token) {
        server.expect(once(), requestTo(TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic YXJjaF9kZW1vX2ludGVybmFsOnNlY3JldA=="))
                .andExpect(content().string("grant_type=client_credentials"))
                .andRespond(withSuccess("{\"access_token\":\"" + token + "\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON));
    }

    @Test
    public void requestsClientCredentialsTokenAndBuildsInternalHeaders() {
        expectToken("t1");

        HttpHeaders headers = provider.headers();

        assertEquals("Bearer t1", headers.getFirst("Authorization"));
        assertEquals("SYS-INTERNAL", headers.getFirst("Access-Code"));
        server.verify();
    }

    @Test
    public void cachesTokenUntilShortlyBeforeExpiry() {
        expectToken("t1");
        assertEquals("t1", provider.token());
        now.set(now.get().plusSeconds(3600 - InternalTokenProvider.EXPIRY_MARGIN_SECONDS - 1));
        assertEquals("t1", provider.token());
        server.verify();

        server.reset();
        expectToken("t2");
        now.set(now.get().plusSeconds(1));
        assertEquals("t2", provider.token());
        server.verify();
    }

    @Test
    public void invalidateForcesNewToken() {
        expectToken("t1");
        expectToken("t2");

        assertEquals("t1", provider.token());
        provider.invalidate();
        assertEquals("t2", provider.token());
        server.verify();
    }

    @Test(expected = IllegalStateException.class)
    public void failsWithoutAccessToken() {
        server.expect(once(), requestTo(TOKEN_URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        provider.token();
    }
}
