package com.huntercodexs.cinegate.order.config.router;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.time.Duration;

/**
 * Calls other microservices through CINEGATE-ROUTER.
 * <ul>
 *   <li>{@link #exchange}: forwards the Bearer token and the Access-Code of the current request (the router
 *   validates the call like any other request). Without an end-user token (jobs, callbacks) it falls back to the
 *   internal service account.</li>
 *   <li>Customer requests (header X-Customer-Id, spec 015) never forward the app token: they use the internal
 *   service account too.</li>
 *   <li>{@link #exchangeInternal}: always uses the internal service account (Access-Code SYS-INTERNAL); required by
 *   /internal/ routes, which the router reserves to internal Access-Codes (spec 003).</li>
 * </ul>
 */
@Component
public class RouterClient {

    public static final String CUSTOMER_HEADER = "X-Customer-Id";

    private final RestTemplate restTemplate;
    private final String routerUrl;
    private final String defaultAccessCode;
    private final InternalTokenProvider internalTokens;

    @Autowired
    public RouterClient(
            RestTemplateBuilder builder,
            @Value("${router.url}") String routerUrl,
            @Value("${router.access-code}") String defaultAccessCode,
            @Value("${router.connect-timeout-ms}") long connectTimeoutMs,
            @Value("${router.read-timeout-ms}") long readTimeoutMs,
            InternalTokenProvider internalTokens) {
        this(builder
                .setConnectTimeout((int) Duration.ofMillis(connectTimeoutMs).toMillis())
                .setReadTimeout((int) Duration.ofMillis(readTimeoutMs).toMillis())
                .build(), routerUrl, defaultAccessCode, internalTokens);
    }

    RouterClient(RestTemplate restTemplate, String routerUrl, String defaultAccessCode,
                 InternalTokenProvider internalTokens) {
        this.restTemplate = restTemplate;
        this.routerUrl = routerUrl;
        this.defaultAccessCode = defaultAccessCode;
        this.internalTokens = internalTokens;
    }

    public <T> ResponseEntity<T> exchange(HttpMethod method, String path, Object body, Class<T> responseType,
                                          Object... uriVariables) {
        return exchangeWithHeaders(new HttpHeaders(), method, path, body, responseType, uriVariables);
    }

    /** Same as {@link #exchange}, adding extra headers (e.g. Idempotency-Key) to the call. */
    public <T> ResponseEntity<T> exchangeWithHeaders(HttpHeaders extraHeaders, HttpMethod method, String path,
                                                     Object body, Class<T> responseType, Object... uriVariables) {
        HttpHeaders headers = forwardedHeaders();
        /*customer requests (spec 015): the app Access-Code only reaches the entry routes, so the calls made on behalf
        of the customer use the internal service account*/
        if (headers.getFirst("Authorization") == null || isCustomerRequest()) {
            return internal(extraHeaders, method, path, body, responseType, uriVariables);
        }
        headers.putAll(extraHeaders);
        return restTemplate.exchange(routerUrl + path, method, new HttpEntity<>(body, headers), responseType,
                uriVariables);
    }

    public <T> ResponseEntity<T> exchangeInternal(HttpMethod method, String path, Object body, Class<T> responseType,
                                                  Object... uriVariables) {
        return internal(new HttpHeaders(), method, path, body, responseType, uriVariables);
    }

    private <T> ResponseEntity<T> internal(HttpHeaders extraHeaders, HttpMethod method, String path, Object body,
                                           Class<T> responseType, Object... uriVariables) {
        try {
            return restTemplate.exchange(routerUrl + path, method, new HttpEntity<>(body, internalHeaders(extraHeaders)),
                    responseType, uriVariables);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.UNAUTHORIZED) {
                throw e;
            }
            /*cached token revoked or expired earlier than announced: one retry with a fresh token*/
            internalTokens.invalidate();
            return restTemplate.exchange(routerUrl + path, method, new HttpEntity<>(body, internalHeaders(extraHeaders)),
                    responseType, uriVariables);
        }
    }

    private HttpHeaders internalHeaders(HttpHeaders extraHeaders) {
        HttpHeaders headers = new HttpHeaders();
        headers.putAll(internalTokens.headers());
        headers.putAll(extraHeaders);
        return headers;
    }

    /*The router sets X-Customer-Id only for a logged customer of the app Access-Code (spec 015)*/
    static boolean isCustomerRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes != null && attributes.getRequest().getHeader(CUSTOMER_HEADER) != null;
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
