package com.huntercodexs.cinegate.useraddresses.config.router;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.time.Duration;

/**
 * Calls other microservices through CINEGATE-ROUTER (same pattern used by CINEGATE-POSTAL-CODE -> CINEGATE-RULES):
 * the Bearer token and the Access-Code received in the current request are forwarded, so the router
 * validates the call like any other request.
 */
@Component
public class RouterClient {

    private final RestTemplate restTemplate;
    private final String routerUrl;
    private final String defaultAccessCode;

    public RouterClient(
            RestTemplateBuilder builder,
            @Value("${router.url}") String routerUrl,
            @Value("${router.access-code}") String defaultAccessCode,
            @Value("${router.connect-timeout-ms}") long connectTimeoutMs,
            @Value("${router.read-timeout-ms}") long readTimeoutMs) {
        this.restTemplate = builder
                .setConnectTimeout((int) Duration.ofMillis(connectTimeoutMs).toMillis())
                .setReadTimeout((int) Duration.ofMillis(readTimeoutMs).toMillis())
                .build();
        this.routerUrl = routerUrl;
        this.defaultAccessCode = defaultAccessCode;
    }

    public <T> ResponseEntity<T> exchange(HttpMethod method, String path, Object body, Class<T> responseType,
                                          Object... uriVariables) {
        return restTemplate.exchange(routerUrl + path, method, new HttpEntity<>(body, forwardedHeaders()),
                responseType, uriVariables);
    }

    HttpHeaders forwardedHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String accessCode = defaultAccessCode;
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            if (request.getHeader("Authorization") != null) {
                headers.set("Authorization", request.getHeader("Authorization"));
            }
            if (request.getHeader("Access-Code") != null) {
                accessCode = request.getHeader("Access-Code");
            }
        }
        headers.set("Access-Code", accessCode);
        return headers;
    }
}
