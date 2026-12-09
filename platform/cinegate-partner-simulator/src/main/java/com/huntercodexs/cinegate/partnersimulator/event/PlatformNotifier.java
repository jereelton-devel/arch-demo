package com.huntercodexs.cinegate.partnersimulator.event;

import com.huntercodexs.cinegate.partnersimulator.config.correlation.CorrelationId;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenant;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PreDestroy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends partner events to the platform webhook (CINEGATE-PARTNER-INTEGRATION through CINEGATE-ROUTER), in the background:
 * <ul>
 *   <li>Authorization: Bearer (partner client_credentials) + Access-Code of the partner;</li>
 *   <li>X-Timestamp + X-Signature (HMAC-SHA256 over timestamp + "." + raw body, see {@link WebhookSigner});</li>
 *   <li>up to maxAttempts tries with linear backoff; every try is signed again (new timestamp), same eventId.</li>
 * </ul>
 * Client errors (4xx) are not retried, except 401 (token renewed), 408 and 429. Lost events are recovered by the
 * platform reconciliation (spec 003).
 */
@Slf4j
@Component
public class PlatformNotifier {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final PlatformTokenProvider tokens;
    private final Clock clock;
    private final ExecutorService executor;
    private final boolean enabled;
    private final String webhookUrl;
    private final String accessCode;
    private final String webhookSecret;
    private final int maxAttempts;
    private final long backoffMs;
    private static final int HISTORY_SIZE = 100;
    private final Deque<PartnerEvent> history = new ArrayDeque<>();
    /*spec 036: credentials of the other cinemas served by the simulator (the main one uses the fields above)*/
    private final Map<String, Credentials> otherTenants = new HashMap<>();

    @Autowired
    public PlatformNotifier(
            RestTemplateBuilder builder,
            ObjectMapper objectMapper,
            PlatformTokenProvider tokens,
            Tenants tenants,
            Clock clock,
            @Value("${partner.platform.token-url}") String tokenUrl,
            @Value("${partner.platform.notifications-enabled:true}") boolean enabled,
            @Value("${partner.platform.webhook-url}") String webhookUrl,
            @Value("${partner.platform.access-code}") String accessCode,
            @Value("${partner.platform.webhook-secret}") String webhookSecret,
            @Value("${partner.platform.max-attempts:3}") int maxAttempts,
            @Value("${partner.platform.backoff-ms:1000}") long backoffMs) {
        this(builder.setConnectTimeout((int) Duration.ofSeconds(3).toMillis())
                        .setReadTimeout((int) Duration.ofSeconds(10).toMillis()).build(),
                objectMapper, tokens, clock, Executors.newSingleThreadExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "platform-notifier");
                    thread.setDaemon(true);
                    return thread;
                }), enabled, webhookUrl, accessCode, webhookSecret, maxAttempts, backoffMs);
        for (Tenant tenant : tenants.all()) {
            if (tenant != tenants.main()) {
                otherTenants.put(tenant.getCode(), new Credentials(
                        new PlatformTokenProvider(builder.build(), clock, tokenUrl, tenant.getClientId(),
                                tenant.getClientSecret()), tenant.getAccessCode(), tenant.getWebhookSecret()));
            }
        }
    }

    /** Spec 036: the event credentials of another cinema (tests). */
    void addTenant(String code, PlatformTokenProvider tokens, String accessCode, String webhookSecret) {
        otherTenants.put(code, new Credentials(tokens, accessCode, webhookSecret));
    }

    private Credentials credentialsOf(PartnerEvent event) {
        Credentials other = event.getTenant() == null ? null : otherTenants.get(event.getTenant());
        return other != null ? other : new Credentials(tokens, accessCode, webhookSecret);
    }

    /** Token, Access-Code and webhook secret of one cinema on the platform. */
    @lombok.Value
    static class Credentials {
        PlatformTokenProvider tokens;
        String accessCode;
        String webhookSecret;
    }

    PlatformNotifier(RestTemplate restTemplate, ObjectMapper objectMapper, PlatformTokenProvider tokens, Clock clock,
                     ExecutorService executor, boolean enabled, String webhookUrl, String accessCode,
                     String webhookSecret, int maxAttempts, long backoffMs) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.tokens = tokens;
        this.clock = clock;
        this.executor = executor;
        this.enabled = enabled;
        this.webhookUrl = webhookUrl;
        this.accessCode = accessCode;
        this.webhookSecret = webhookSecret;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.backoffMs = Math.max(0, backoffMs);
    }

    /** Queues the event for delivery (never blocks nor fails the caller). */
    public void publish(PartnerEvent event) {
        remember(event);
        if (!enabled) {
            log.info("Platform notifications disabled, event not sent: " + event.getType() + " " + event.getEventId());
            return;
        }
        executor.execute(CorrelationId.propagate(() -> deliver(event))); /*keeps the correlation id of the caller (spec 040)*/
    }

    /** Delivers the event with retries. Returns true when the platform accepted it (2xx). */
    boolean deliver(PartnerEvent event) {
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(event);
        } catch (JsonProcessingException e) {
            log.error("Event not serializable: " + event.getEventId(), e);
            return false;
        }
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                send(event, body);
                log.info("Event delivered: " + event.getType() + " " + event.getEventId() + " (attempt " + attempt + ")");
                return true;
            } catch (HttpStatusCodeException e) {
                log.warn("Platform rejected event " + event.getEventId() + ": " + e.getStatusCode().value()
                        + " (attempt " + attempt + ")");
                if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                    credentialsOf(event).getTokens().invalidate();
                } else if (!retryable(e.getStatusCode())) {
                    return false;
                }
            } catch (RestClientException | IllegalStateException e) {
                log.warn("Event " + event.getEventId() + " not delivered: " + e.getMessage() + " (attempt " + attempt + ")");
            }
            pause(attempt);
        }
        log.error("Event lost after " + maxAttempts + " attempts: " + event);
        return false;
    }

    private void send(PartnerEvent event, byte[] body) {
        restTemplate.exchange(webhookUrl, HttpMethod.POST, new HttpEntity<>(body, headers(event, body, true, 0)),
                String.class);
    }

    private HttpHeaders headers(PartnerEvent event, byte[] body, boolean validSignature, long timestampSkewSeconds) {
        Credentials credentials = credentialsOf(event);
        String timestamp = String.valueOf(clock.instant().getEpochSecond() + timestampSkewSeconds);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + credentials.getTokens().token());
        headers.set("Access-Code", credentials.getAccessCode());
        headers.set(WebhookSigner.TIMESTAMP_HEADER, timestamp);
        String secret = validSignature ? credentials.getWebhookSecret() : credentials.getWebhookSecret() + "-wrong";
        headers.set(WebhookSigner.SIGNATURE_HEADER, WebhookSigner.sign(secret, timestamp, body));
        return headers;
    }

    /**
     * Demo controls (spec 022): one synchronous try, without retries, optionally with a wrong signature or a shifted
     * timestamp, so a test can see how the platform answers. The event is remembered (it can be replayed).
     */
    public Delivery sendOnce(PartnerEvent event, boolean validSignature, long timestampSkewSeconds) {
        remember(event);
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("event not serializable", e);
        }
        try {
            String response = restTemplate.exchange(webhookUrl, HttpMethod.POST,
                    new HttpEntity<>(body, headers(event, body, validSignature, timestampSkewSeconds)), String.class)
                    .getBody();
            log.info("Demo event sent: " + event.getType() + " " + event.getEventId());
            return new Delivery(true, HttpStatus.OK.value(), response);
        } catch (HttpStatusCodeException e) {
            log.info("Demo event " + event.getEventId() + " rejected by the platform: " + e.getStatusCode().value());
            return new Delivery(false, e.getStatusCode().value(), e.getResponseBodyAsString());
        } catch (RestClientException | IllegalStateException e) {
            log.warn("Demo event " + event.getEventId() + " not sent: " + e.getMessage());
            return new Delivery(false, 0, e.getMessage());
        }
    }

    /** Events sent (or queued) recently, newest first; spec 036: only the ones of the request cinema. */
    public List<PartnerEvent> recent() {
        synchronized (history) {
            List<PartnerEvent> list = new ArrayList<>();
            for (PartnerEvent event : history) {
                if (event.getTenant() == null || TenantContext.allows(event.getTenant())) {
                    list.add(event);
                }
            }
            return Collections.unmodifiableList(list);
        }
    }

    public Optional<PartnerEvent> recent(String eventId) {
        return recent().stream().filter(event -> event.getEventId().equals(eventId)).findFirst();
    }

    private void remember(PartnerEvent event) {
        synchronized (history) {
            history.remove(event);
            history.addFirst(event);
            while (history.size() > HISTORY_SIZE) {
                history.removeLast();
            }
        }
    }

    /** Result of {@link #sendOnce}: platform HTTP status (0 = not reached) and response body. */
    @lombok.Value
    public static class Delivery {
        boolean delivered;
        int platformStatus;
        String platformBody;
    }

    private static boolean retryable(HttpStatus status) {
        return status.is5xxServerError() || status == HttpStatus.REQUEST_TIMEOUT || status == HttpStatus.TOO_MANY_REQUESTS;
    }

    private void pause(int attempt) {
        if (attempt >= maxAttempts || backoffMs == 0) {
            return;
        }
        try {
            Thread.sleep(backoffMs * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
