package com.huntercodexs.cinegate.partnerintegration.event;

import com.huntercodexs.cinegate.partnerintegration.domain.Money;
import com.huntercodexs.cinegate.partnerintegration.domain.ChargeMethod;
import org.springframework.test.util.ReflectionTestUtils;
import com.huntercodexs.cinegate.partnerintegration.domain.ConnectorType;
import com.huntercodexs.cinegate.partnerintegration.domain.BaseUrl;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.config.router.RouterClient;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import com.huntercodexs.cinegate.partnerintegration.dto.ForwardedPartnerEventDto;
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

    private static final String PATH = "/huntercodexs/api/v1/cinegate/internal/partner-events";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);

    private PartnerEventForwarder forwarder;
    private static final String PARTNER_ID = "00000000-0000-4000-8000-000000000001";
    private PartnerEventEntity event;

    @Before
    public void setUp() {
        forwarder = new PartnerEventForwarder();
        forwarder.routerClient = mock(RouterClient.class);
        forwarder.repository = mock(PartnerEventRepository.class);
        forwarder.partners = mock(PartnerRepository.class);
        PartnerEntity partner = PartnerEntity.register("CINE-DEMO", "Cine Demo", BaseUrl.of("http://localhost:33010"),
                ConnectorType.SIMULATOR);
        ReflectionTestUtils.setField(partner, "publicId", PARTNER_ID);
        when(forwarder.partners.findById(1L)).thenReturn(Optional.of(partner));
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
        /*spec 025: the partner goes to CINEGATE-ORDER by its public id*/
        assertEquals(PARTNER_ID, dto.getPartnerId());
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

    @Test
    public void chargeDataIsForwarded() {
        event.withCharge("c-1", ChargeMethod.CREDIT_CARD, Money.of("50"), "TX-1", NOW.minusSeconds(5), null);
        when(forwarder.routerClient.exchangeInternal(any(), any(), any(), any())).thenReturn(ResponseEntity.ok("{}"));

        assertTrue(forwarder.forward(10L));

        ArgumentCaptor<Object> body = ArgumentCaptor.forClass(Object.class);
        verify(forwarder.routerClient).exchangeInternal(any(), any(), body.capture(), any());
        ForwardedPartnerEventDto.Charge charge = ((ForwardedPartnerEventDto) body.getValue()).getCharge();
        assertEquals("c-1", charge.getChargeId());
        assertEquals("CREDIT_CARD", charge.getMethod());
        assertEquals(new java.math.BigDecimal("50.00"), charge.getAmount());
        assertEquals("TX-1", charge.getTransactionId());
        assertEquals(NOW.minusSeconds(5), charge.getPaidAt());
    }
}
