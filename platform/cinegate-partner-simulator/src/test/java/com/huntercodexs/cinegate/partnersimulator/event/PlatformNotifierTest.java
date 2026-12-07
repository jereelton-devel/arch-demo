package com.huntercodexs.cinegate.partnersimulator.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class PlatformNotifierTest {

    private static final String URL = "http://router/huntercodexs/api/v1/cinegate/partners/events";
    private static final String SECRET = "test-secret";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    private RestTemplate restTemplate;
    private MockRestServiceServer server;
    private PlatformTokenProvider tokens;
    private ExecutorService executor;
    private final List<MockClientHttpRequest> requests = new ArrayList<>();

    @Before
    public void setUp() {
        restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();
        tokens = mock(PlatformTokenProvider.class);
        when(tokens.token()).thenReturn("tk-1");
        executor = mock(ExecutorService.class);
    }

    private PlatformNotifier notifier(boolean enabled) {
        return new PlatformNotifier(restTemplate, new ObjectMapper(), tokens, Clock.fixed(NOW, ZoneOffset.UTC), executor,
                enabled, URL, "PTN-CINE-DEMO", SECRET, 3, 0);
    }

    private static PartnerEvent event() {
        return PartnerEvent.showtimeCanceled(NOW, 1L);
    }

    private org.springframework.test.web.client.RequestMatcher capture() {
        return request -> requests.add((MockClientHttpRequest) request);
    }

    @Test
    public void deliversSignedEventWithPartnerCredentials() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer tk-1"))
                .andExpect(header("Access-Code", "PTN-CINE-DEMO"))
                .andExpect(header("X-Timestamp", String.valueOf(NOW.getEpochSecond())))
                .andExpect(jsonPath("$.type").value("SHOWTIME_CANCELED"))
                .andExpect(jsonPath("$.showtimeId").value("1"))
                .andExpect(jsonPath("$.reservationCode").doesNotExist())
                .andExpect(capture())
                .andRespond(withSuccess());

        assertTrue(notifier(true).deliver(event()));
        server.verify();

        MockClientHttpRequest request = requests.get(0);
        String timestamp = request.getHeaders().getFirst("X-Timestamp");
        assertEquals(WebhookSigner.sign(SECRET, timestamp, request.getBodyAsBytes()),
                request.getHeaders().getFirst("X-Signature"));
    }

    @Test
    public void retriesServerErrorsWithTheSameEventId() {
        server.expect(times(2), requestTo(URL)).andExpect(capture()).andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        server.expect(requestTo(URL)).andExpect(capture()).andRespond(withSuccess());

        assertTrue(notifier(true).deliver(event()));
        server.verify();
        assertEquals(3, requests.size());
        String body = new String(requests.get(0).getBodyAsBytes(), StandardCharsets.UTF_8);
        assertEquals(body, new String(requests.get(2).getBodyAsBytes(), StandardCharsets.UTF_8));
    }

    @Test
    public void givesUpAfterMaxAttempts() {
        server.expect(times(3), requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertFalse(notifier(true).deliver(event()));
        server.verify();
    }

    @Test
    public void clientErrorIsNotRetried() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertFalse(notifier(true).deliver(event()));
        server.verify();
    }

    @Test
    public void unauthorizedRenewsTheTokenAndRetries() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo(URL)).andRespond(withSuccess());
        assertTrue(notifier(true).deliver(event()));
        server.verify();
        verify(tokens).invalidate();
    }

    @Test
    public void tokenFailureCountsAsAnAttempt() {
        when(tokens.token()).thenThrow(new IllegalStateException("no token")).thenReturn("tk-2");
        server.expect(requestTo(URL)).andExpect(header("Authorization", "Bearer tk-2")).andRespond(withSuccess());
        assertTrue(notifier(true).deliver(event()));
        server.verify();
    }

    @Test
    public void publishQueuesOnlyWhenEnabled() {
        notifier(false).publish(event());
        verifyZeroInteractions(executor);

        notifier(true).publish(event());
        verify(executor).execute(any(Runnable.class));
    }

    @Test
    public void sendOnceWithAWrongSignatureAndShiftedTimestampDoesNotRetry() {
        server.expect(times(1), requestTo(URL))
                .andExpect(header("X-Timestamp", String.valueOf(NOW.getEpochSecond() - 900)))
                .andExpect(capture())
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("{\"errorCode\":8010}"));

        PlatformNotifier.Delivery delivery = notifier(true).sendOnce(event(), false, -900);
        server.verify();

        assertFalse(delivery.isDelivered());
        assertEquals(401, delivery.getPlatformStatus());
        assertEquals("{\"errorCode\":8010}", delivery.getPlatformBody());
        MockClientHttpRequest request = requests.get(0);
        assertNotEquals(WebhookSigner.sign(SECRET, request.getHeaders().getFirst("X-Timestamp"),
                request.getBodyAsBytes()), request.getHeaders().getFirst("X-Signature"));
        verify(tokens, never()).invalidate();
    }

    @Test
    public void sendOnceWithAValidSignature() {
        server.expect(requestTo(URL)).andExpect(capture()).andRespond(withSuccess("{\"status\":\"DUPLICATE\"}",
                org.springframework.http.MediaType.APPLICATION_JSON));

        PlatformNotifier.Delivery delivery = notifier(true).sendOnce(event(), true, 0);

        assertTrue(delivery.isDelivered());
        assertEquals(200, delivery.getPlatformStatus());
        MockClientHttpRequest request = requests.get(0);
        assertEquals(WebhookSigner.sign(SECRET, request.getHeaders().getFirst("X-Timestamp"), request.getBodyAsBytes()),
                request.getHeaders().getFirst("X-Signature"));
    }

    @Test
    public void recentEventsNewestFirstEvenWhenDisabled() {
        PlatformNotifier notifier = notifier(false);
        PartnerEvent first = event();
        PartnerEvent second = event();
        notifier.publish(first);
        notifier.publish(second);

        assertEquals(second, notifier.recent().get(0));
        assertEquals(first, notifier.recent().get(1));
        assertEquals(first, notifier.recent(first.getEventId()).get());
        assertFalse(notifier.recent("missing").isPresent());
        for (int i = 0; i < 120; i++) {
            notifier.publish(event());
        }
        assertEquals(100, notifier.recent().size());
    }

    @Test
    public void anotherCinemaSendsWithItsOwnCredentials() {
        PlatformTokenProvider centroTokens = mock(PlatformTokenProvider.class);
        when(centroTokens.token()).thenReturn("tk-centro");
        PlatformNotifier notifier = notifier(true);
        notifier.addTenant("CINE-CENTRO", centroTokens, "PTN-CINE-CENTRO", "centro-secret");
        server.expect(times(1), requestTo(URL))
                .andExpect(header("Authorization", "Bearer tk-centro"))
                .andExpect(header("Access-Code", "PTN-CINE-CENTRO"))
                .andExpect(capture())
                .andRespond(withSuccess());

        assertTrue(notifier.deliver(event().fromTenant("CINE-CENTRO")));
        server.verify();
        MockClientHttpRequest sent = requests.get(0);
        String timestamp = sent.getHeaders().getFirst("X-Timestamp");
        assertEquals(WebhookSigner.sign("centro-secret", timestamp, sent.getBodyAsBytes()),
                sent.getHeaders().getFirst("X-Signature"));
        assertFalse(new String(sent.getBodyAsBytes(), StandardCharsets.UTF_8).contains("tenant"));
        verify(tokens, never()).token();
    }

    @Test
    public void recentEventsShowOnlyTheCinemaOfTheRequest() {
        PlatformNotifier notifier = notifier(false);
        notifier.publish(event().fromTenant("CINE-DEMO"));
        notifier.publish(event().fromTenant("CINE-CENTRO"));
        com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantTesting.as(
                com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantTesting.CENTRO,
                () -> assertEquals("CINE-CENTRO", notifier.recent().get(0).getTenant()));
        assertEquals(2, notifier.recent().size());
    }
}
