package com.huntercodexs.archdemo.partnerintegration.event;

import com.huntercodexs.archdemo.partnerintegration.config.router.RouterClient;
import com.huntercodexs.archdemo.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.archdemo.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.archdemo.partnerintegration.domain.*;
import com.huntercodexs.archdemo.partnerintegration.dto.ForwardedPartnerEventDto;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class PartnerEventForwarderTest {

    private static final String PATH = "/huntercodexs/arch-demo/service-order/api/internal/partner-events";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);

    private PartnerEventForwarder forwarder;
    private PartnerEventEntity event;

    @Before
    public void setUp() {
        forwarder = new PartnerEventForwarder();
        forwarder.routerClient = mock(RouterClient.class);
        forwarder.repository = mock(PartnerEventRepository.class);
        forwarder.clock = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
        forwarder.orderPath = PATH;
        forwarder.maxAttempts = 2;
        event = PartnerEventEntity.receive(1L, "ev-1", PartnerEventType.RESERVATION_EXPIRED, ShowtimeId.of("1"),
                ReservationCode.of("r-1"), SeatSelection.of(Arrays.asList("A1", "A2")), NOW.minusSeconds(2), NOW);
        when(forwarder.repository.findById(10L)).thenReturn(Optional.of(event));
    }

    @Test
    public void forwardsToOrderWithTheInternalAccount() {
        when(forwarder.routerClient.exchangeInternal(eq(HttpMethod.POST), eq(PATH), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("{}"));

        assertTrue(forwarder.forward(10L));

        ArgumentCaptor<Object> body = ArgumentCaptor.forClass(Object.class);
        verify(forwarder.routerClient).exchangeInternal(eq(HttpMethod.POST), eq(PATH), body.capture(), eq(String.class));
        ForwardedPartnerEventDto dto = (ForwardedPartnerEventDto) body.getValue();
        assertEquals("ev-1", dto.getEventId());
        assertEquals(Long.valueOf(1), dto.getPartnerId());
        assertEquals("RESERVATION_EXPIRED", dto.getType());
        assertEquals("r-1", dto.getReservationCode());
        assertEquals(Arrays.asList("A1", "A2"), dto.getSeats());
        assertEquals(PartnerEventStatus.FORWARDED, event.getStatus());
        assertEquals(NOW, event.getForwardedAt());
        verify(forwarder.repository).save(event);

        assertFalse("already forwarded", forwarder.forward(10L));
        verify(forwarder.routerClient, times(1)).exchangeInternal(any(), any(), any(), any());
    }

    @Test
    public void failuresStayPendingUntilTheMaximumAttempts() {
        when(forwarder.routerClient.exchangeInternal(any(), any(), any(), any()))
                .thenThrow(new ResourceAccessException("down"))
                .thenThrow(new HttpClientErrorException(HttpStatus.NOT_FOUND));

        assertFalse(forwarder.forward(10L));
        assertEquals(PartnerEventStatus.PENDING, event.getStatus());
        assertFalse(forwarder.forward(10L));
        assertEquals(PartnerEventStatus.FAILED, event.getStatus());
        assertEquals(2, event.getForwardAttempts());
        assertFalse(forwarder.forward(10L));
        verify(forwarder.routerClient, times(2)).exchangeInternal(any(), any(), any(), any());
    }

    @Test
    public void unknownEventIsIgnored() {
        assertFalse(forwarder.forward(99L));
        verifyZeroInteractions(forwarder.routerClient);
    }
}
