package com.huntercodexs.cinegate.partnerintegration.service;

import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.config.partner.PartnerCredentials;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerEventAckDto;
import com.huntercodexs.cinegate.partnerintegration.event.PartnerEventForwarder;
import com.huntercodexs.cinegate.partnerintegration.webhook.WebhookSignatureVerifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

public class PartnerEventServiceTest {

    static final String SECRET = "test-webhook-secret";
    static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    static final String TS = String.valueOf(NOW.getEpochSecond());

    private PartnerEventService service;
    private PartnerEntity partner;

    static String event(String type, String extra) {
        return "{\"eventId\":\"ev-1\",\"type\":\"" + type + "\",\"occurredAt\":\"2026-12-03T11:59:58Z\","
                + "\"showtimeId\":\"1\"" + extra + "}";
    }

    static final String EXPIRED = event("RESERVATION_EXPIRED", ",\"reservationCode\":\"r-1\",\"seats\":[\"A1\",\"A2\"]");

    @Before
    public void setUp() {
        service = new PartnerEventService();
        service.partnerRepository = mock(PartnerRepository.class);
        service.eventRepository = mock(PartnerEventRepository.class);
        service.forwarder = mock(PartnerEventForwarder.class);
        service.credentials = new PartnerCredentials();
        service.credentials.getWebhookSecrets().put("cine-demo", SECRET);
        service.objectMapper = new ObjectMapper();
        service.clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service.toleranceSeconds = 300;

        partner = PartnerEntity.register("CINE-DEMO", "Cine Demo", BaseUrl.of("http://localhost:33010"),
                ConnectorType.SIMULATOR);
        ReflectionTestUtils.setField(partner, "id", 1L);
        ReflectionTestUtils.setField(partner, "publicId", "00000000-0000-4000-8000-000000000001");
        when(service.partnerRepository.findByCode("CINE-DEMO")).thenReturn(Optional.of(partner));
        when(service.eventRepository.findByPartnerIdAndEventId(anyLong(), any())).thenReturn(Optional.empty());
        when(service.eventRepository.save(any())).thenAnswer(call -> {
            PartnerEventEntity entity = call.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", 10L);
            return entity;
        });
    }

    private PartnerEventAckDto receive(String partnerCode, String timestamp, String body) {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return service.receive(partnerCode, timestamp, WebhookSignatureVerifier.sign(SECRET, timestamp, bytes), bytes);
    }

    @Test
    public void validEventIsStoredAndForwarded() {
        PartnerEventAckDto ack = receive("CINE-DEMO", TS, EXPIRED);

        assertEquals("ev-1", ack.getEventId());
        assertEquals("ACCEPTED", ack.getStatus());
        ArgumentCaptor<PartnerEventEntity> saved = ArgumentCaptor.forClass(PartnerEventEntity.class);
        verify(service.eventRepository).save(saved.capture());
        PartnerEventEntity event = saved.getValue();
        assertEquals(Long.valueOf(1), event.getPartnerId());
        assertEquals(PartnerEventType.RESERVATION_EXPIRED, event.getType());
        assertEquals("r-1", event.getReservationCode());
        assertEquals(Arrays.asList("A1", "A2"), event.seatList());
        assertEquals(LocalDateTime.of(2026, 12, 3, 11, 59, 58), event.getOccurredAt());
        assertEquals(PartnerEventStatus.PENDING, event.getStatus());
        verify(service.forwarder).forwardAsync(10L);
    }

    @Test
    public void repeatedEventIsAcknowledgedWithoutProcessing() {
        PartnerEventEntity stored = mock(PartnerEventEntity.class);
        when(service.eventRepository.findByPartnerIdAndEventId(1L, "ev-1")).thenReturn(Optional.of(stored));

        assertEquals("DUPLICATE", receive("CINE-DEMO", TS, EXPIRED).getStatus());
        verify(service.eventRepository, never()).save(any());
        verifyZeroInteractions(service.forwarder);
    }

    @Test
    public void concurrentRepetitionIsAcknowledgedWithoutProcessing() {
        doThrow(new DataIntegrityViolationException("uk")).when(service.eventRepository).save(any());
        assertEquals("DUPLICATE", receive("CINE-DEMO", TS, EXPIRED).getStatus());
        verifyZeroInteractions(service.forwarder);
    }

    @Test
    public void onlyPartnerCredentialsSendEvents() {
        assertError(8008, () -> receive(null, TS, EXPIRED));
        assertError(8008, () -> receive("cine demo", TS, EXPIRED));
        assertError(8008, () -> receive("OTHER", TS, EXPIRED));
    }

    @Test
    public void signatureIsCheckedWithTheSecretOfThePartnerOfTheCredential() {
        byte[] body = EXPIRED.getBytes(StandardCharsets.UTF_8);
        assertError(8010, () -> service.receive("CINE-DEMO", TS, null, body));
        assertError(8010, () -> service.receive("CINE-DEMO", TS,
                WebhookSignatureVerifier.sign("other-secret", TS, body), body));
        assertError(8010, () -> service.receive("CINE-DEMO", TS, WebhookSignatureVerifier.sign(SECRET, TS, body),
                EXPIRED.replace("r-1", "r-2").getBytes(StandardCharsets.UTF_8)));
        assertError(8010, () -> service.receive("CINE-DEMO", null, WebhookSignatureVerifier.sign(SECRET, TS, body), body));
        verifyZeroInteractions(service.eventRepository);
    }

    @Test
    public void partnerWithoutSecretIsRejected() {
        service.credentials.getWebhookSecrets().clear();
        assertError(8010, () -> receive("CINE-DEMO", TS, EXPIRED));
    }

    @Test
    public void timestampOutOfTheWindowIsRejected() {
        assertError(8011, () -> receive("CINE-DEMO", String.valueOf(NOW.getEpochSecond() - 301), EXPIRED));
        assertError(8011, () -> receive("CINE-DEMO", String.valueOf(NOW.getEpochSecond() + 301), EXPIRED));
        assertEquals("ACCEPTED", receive("CINE-DEMO", String.valueOf(NOW.getEpochSecond() - 300), EXPIRED).getStatus());
    }

    @Test
    public void invalidEvents() {
        assertError(8009, () -> receive("CINE-DEMO", TS, "not json"));
        assertError(8009, () -> receive("CINE-DEMO", TS, event("UNKNOWN", "")));
        assertError(8009, () -> receive("CINE-DEMO", TS, event("RESERVATION_EXPIRED", "")));
        assertError(8009, () -> receive("CINE-DEMO", TS, event("SEATS_CHANGED", "")));
        assertError(8009, () -> receive("CINE-DEMO", TS, event("SEATS_CHANGED", ",\"seats\":[\"A1\",\"A1\"]")));
        assertError(8009, () -> receive("CINE-DEMO", TS, event("SHOWTIME_CANCELED", "").replace("\"1\"", "\"a b\"")));
        assertError(8009, () -> receive("CINE-DEMO", TS, event("SHOWTIME_CANCELED", "").replace("ev-1", "ev 1")));
        assertError(8009, () -> receive("CINE-DEMO", TS, event("SHOWTIME_CANCELED", "").replace("2026-12-03T11:59:58Z", "ontem")));
        verify(service.eventRepository, never()).save(any());
    }

    @Test
    public void eventOfAnotherPartnerIsForbidden() {
        assertError(8008, () -> receive("CINE-DEMO", TS, event("SHOWTIME_CANCELED", ",\"partnerId\":\"00000000-0000-4000-8000-000000000002\"")));
        assertEquals("ACCEPTED", receive("CINE-DEMO", TS, event("SHOWTIME_CANCELED", ",\"partnerId\":\"00000000-0000-4000-8000-000000000001\"")).getStatus());
    }

    static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
