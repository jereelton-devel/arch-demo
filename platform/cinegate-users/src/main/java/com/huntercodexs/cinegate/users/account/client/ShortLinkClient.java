package com.huntercodexs.cinegate.users.account.client;

import com.huntercodexs.cinegate.users.config.router.RouterClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * CINEGATE-SHORTENER (spec 041, internal service account): short link for the links e-mailed to the user. Never fails
 * the caller: any error (or the feature off) gives an empty result and the e-mail carries the long link (D6).
 */
@Slf4j
@Component
public class ShortLinkClient {

    static final String SHORT_LINKS_PATH = "/huntercodexs/api/v1/cinegate/internal/short-links";

    private final RouterClient routerClient;
    private final boolean enabled;

    @Autowired
    public ShortLinkClient(RouterClient routerClient,
                           @Value("${users.short-link.enabled:true}") boolean enabled) {
        this.routerClient = routerClient;
        this.enabled = enabled;
    }

    @SuppressWarnings("rawtypes")
    public Optional<String> shorten(String targetUrl, Duration validity) {
        if (!enabled) {
            return Optional.empty();
        }
        Map<String, Object> request = new HashMap<>();
        request.put("targetUrl", targetUrl);
        request.put("ttlSeconds", validity.getSeconds());
        try {
            ResponseEntity<Map> response = routerClient.exchangeInternal(HttpMethod.POST, SHORT_LINKS_PATH, request,
                    Map.class);
            Object shortUrl = response.getBody() == null ? null : response.getBody().get("shortUrl");
            if (shortUrl instanceof String && !((String) shortUrl).isEmpty()) {
                return Optional.of((String) shortUrl);
            }
            log.warn("CINEGATE-SHORTENER answered without shortUrl: the long link is used");
        } catch (RuntimeException e) {
            /*RestClientException, or the internal token not available*/
            log.warn("CINEGATE-SHORTENER request failed (the long link is used): " + e.getMessage());
        }
        return Optional.empty();
    }
}
