package com.huntercodexs.cinegate.partnersimulator.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

/**
 * OAuth2 token of the partner on the platform (client_credentials of the partner client, through CINEGATE-ROUTER),
 * cached until shortly before it expires. Same credential the partner uses to call the platform API.
 */
@Slf4j
@Component
public class PlatformTokenProvider {

    static final long EXPIRY_MARGIN_SECONDS = 30;

    private final RestTemplate restTemplate;
    private final Clock clock;
    private final String tokenUrl;
    private final String basicAuth;

    private String token;
    private Instant expiresAt = Instant.EPOCH;

    @Autowired
    public PlatformTokenProvider(
            RestTemplateBuilder builder,
            Clock clock,
            @Value("${partner.platform.token-url}") String tokenUrl,
            @Value("${partner.platform.client-id}") String clientId,
            @Value("${partner.platform.client-secret}") String clientSecret) {
        this(builder.build(), clock, tokenUrl, clientId, clientSecret);
    }

    PlatformTokenProvider(RestTemplate restTemplate, Clock clock, String tokenUrl, String clientId,
                          String clientSecret) {
        this.restTemplate = restTemplate;
        this.clock = clock;
        this.tokenUrl = tokenUrl;
        this.basicAuth = Base64.getEncoder()
                .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
    }

    public synchronized String token() {
        if (token == null || !clock.instant().isBefore(expiresAt)) {
            requestToken();
        }
        return token;
    }

    public synchronized void invalidate() {
        token = null;
        expiresAt = Instant.EPOCH;
    }

    @SuppressWarnings("unchecked")
    private void requestToken() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set("Authorization", "Basic " + basicAuth);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");

        Map<String, Object> body = restTemplate.postForObject(tokenUrl, new HttpEntity<>(form, headers), Map.class);
        if (body == null || body.get("access_token") == null) {
            throw new IllegalStateException("Platform token not returned");
        }
        long expiresIn = body.get("expires_in") instanceof Number ? ((Number) body.get("expires_in")).longValue() : 0;
        token = String.valueOf(body.get("access_token"));
        expiresAt = clock.instant().plusSeconds(Math.max(0, expiresIn - EXPIRY_MARGIN_SECONDS));
    }
}
