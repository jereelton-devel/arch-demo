package com.huntercodexs.cinegate.partnerintegration.config.router;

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
 * Internal service account (spec 003): OAuth2 client_credentials token of the client "cinegate_internal" plus the
 * Access-Code SYS-INTERNAL, used when there is no end-user request to forward (jobs, callbacks) and for /internal/
 * routes. The token is requested through CINEGATE-ROUTER and cached until shortly before it expires.
 */
@Slf4j
@Component
public class InternalTokenProvider {

    static final long EXPIRY_MARGIN_SECONDS = 30;

    private final RestTemplate restTemplate;
    private final Clock clock;
    private final String tokenUrl;
    private final String basicAuth;
    private final String accessCode;

    private String token;
    private Instant expiresAt = Instant.EPOCH;

    @Autowired
    public InternalTokenProvider(
            RestTemplateBuilder builder,
            @Value("${router.url}") String routerUrl,
            @Value("${internal.token-path}") String tokenPath,
            @Value("${internal.client-id}") String clientId,
            @Value("${internal.client-secret}") String clientSecret,
            @Value("${internal.access-code}") String accessCode) {
        this(builder.build(), Clock.systemUTC(), routerUrl + tokenPath, clientId, clientSecret, accessCode);
    }

    InternalTokenProvider(RestTemplate restTemplate, Clock clock, String tokenUrl, String clientId,
                          String clientSecret, String accessCode) {
        this.restTemplate = restTemplate;
        this.clock = clock;
        this.tokenUrl = tokenUrl;
        this.basicAuth = Base64.getEncoder()
                .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        this.accessCode = accessCode;
    }

    /** Headers of the internal service account: Bearer token + internal Access-Code. */
    public HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token());
        headers.set("Access-Code", accessCode);
        return headers;
    }

    public synchronized String token() {
        if (token == null || !clock.instant().isBefore(expiresAt)) {
            requestToken();
        }
        return token;
    }

    /** Forgets the cached token (e.g. after a 401), so the next call requests a new one. */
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
            throw new IllegalStateException("Internal token not returned by the authorizator");
        }
        long expiresIn = body.get("expires_in") instanceof Number ? ((Number) body.get("expires_in")).longValue() : 0;
        token = String.valueOf(body.get("access_token"));
        expiresAt = clock.instant().plusSeconds(Math.max(0, expiresIn - EXPIRY_MARGIN_SECONDS));
        log.info("Internal service token obtained (expires in " + expiresIn + "s)");
    }
}
