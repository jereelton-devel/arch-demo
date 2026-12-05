package com.huntercodexs.cinegate.partnersimulator.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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

    @Autowired
    public PlatformNotifier(
            RestTemplateBuilder builder,
            ObjectMapper objectMapper,
            PlatformTokenProvider tokens,
            Clock clock,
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
        if (!enabled) {
            log.info("Platform notifications disabled, event not sent: " + event.getType() + " " + event.getEventId());
            return;
        }
        executor.execute(() -> deliver(event));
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
                send(body);
                log.info("Event delivered: " + event.getType() + " " + event.getEventId() + " (attempt " + attempt + ")");
                return true;
            } catch (HttpStatusCodeException e) {
                log.warn("Platform rejected event " + event.getEventId() + ": " + e.getStatusCode().value()
                        + " (attempt " + attempt + ")");
                if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                    tokens.invalidate();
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

    private void send(byte[] body) {
        String timestamp = String.valueOf(clock.instant().getEpochSecond());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + tokens.token());
        headers.set("Access-Code", accessCode);
        headers.set(WebhookSigner.TIMESTAMP_HEADER, timestamp);
        headers.set(WebhookSigner.SIGNATURE_HEADER, WebhookSigner.sign(webhookSecret, timestamp, body));
        restTemplate.exchange(webhookUrl, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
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
