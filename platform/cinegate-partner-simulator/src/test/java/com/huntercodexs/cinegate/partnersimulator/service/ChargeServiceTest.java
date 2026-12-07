package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.*;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeRequestDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static com.huntercodexs.cinegate.partnersimulator.service.ReservationServiceTest.assertError;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Charges of the simulated partner (spec 026): one per reservation, paying sells the seats, refusal releases them,
 * expiration with the reservation, late payment, refund and invoice, each announced once to the platform.
 */
public class ChargeServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final LocalDateTime NOW_LOCAL = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);

    private ChargeService service;
    private ShowtimeEntity showtime;
    private ReservationEntity reservation;
    private final AtomicReference<ChargeEntity> stored = new AtomicReference<>();

    @Before
    public void setUp() {
        service = new ChargeService();
        service.reservationRepository = mock(ReservationRepository.class);
        service.chargeRepository = mock(ChargeRepository.class);
        service.events = mock(PartnerEvents.class);
        service.clock = Clock.fixed(NOW, ZoneOffset.UTC);

        showtime = ShowtimeEntity.create("Filme", "Sala 1", NOW_LOCAL.plusDays(1), Money.of("30"), RoomLayout.of(2, 2));
        ReflectionTestUtils.setField(showtime, "id", 1L);
        reservation = ReservationEntity.reserve(showtime, SeatSelection.of(Collections.singletonList("A1")), NOW_LOCAL,
                NOW_LOCAL.plusMinutes(10), null);
        when(service.reservationRepository.findByCode(reservation.getCode())).thenReturn(Optional.of(reservation));
        when(service.chargeRepository.save(any())).thenAnswer(call -> {
            stored.set(call.getArgument(0));
            return call.getArgument(0);
        });
        when(service.chargeRepository.findByReservation(reservation)).thenAnswer(call -> Optional.ofNullable(stored.get()));
        when(service.chargeRepository.findByChargeId(any())).thenAnswer(call -> Optional.ofNullable(stored.get())
                .filter(charge -> charge.getChargeId().equals(call.getArgument(0))));
    }

    private static ChargeRequestDto request(String method) {
        ChargeRequestDto request = new ChargeRequestDto();
        request.setAmount(new BigDecimal("50.00"));
        request.setMethod(method);
        request.setExpiresAt(NOW_LOCAL.plusMinutes(30));
        return request;
    }

    private String code() {
        return reservation.getCode().value();
    }

    private PartnerEvent lastEvent(int times) {
        ArgumentCaptor<PartnerEvent> event = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(service.events, times(times)).publishAfterCommit(event.capture());
        return event.getValue();
    }

    @Test
    public void pixChargeExpiresWithTheReservationAndIsAskedOnce() {
        ChargeDto charge = service.request(code(), request("PIX"));

        assertEquals("PENDING", charge.getStatus());
        assertEquals(NOW_LOCAL.plusMinutes(10), charge.getExpiresAt());
        assertTrue(charge.getPixQrCode().startsWith("PIX-PARTNER-SIM|" + charge.getChargeId()));
        assertNull(charge.getCheckoutUrl());
        assertEquals(charge.getChargeId(), service.request(code(), request("CREDIT_CARD")).getChargeId());
        verify(service.chargeRepository, times(1)).save(any());
        verifyZeroInteractions(service.events);
    }

    @Test
    public void cardChargeHasThePartnerCheckout() {
        ChargeDto charge = service.request(code(), request("CREDIT_CARD"));
        /*spec 034: the checkout page of the Cine Demo app, <base>/<chargeId>*/
        assertEquals("http://localhost:4300/checkout/" + charge.getChargeId(), charge.getCheckoutUrl());
        assertNull(charge.getPixQrCode());
    }

    @Test
    public void reservationNotHeldCannotBeCharged() {
        reservation.release(NOW_LOCAL);
        assertError(9014, () -> service.request(code(), request("PIX")));
    }

    @Test
    public void payingSellsTheSeatsAndAnnouncesTheChargeWithTheInvoice() {
        String chargeId = service.request(code(), request("PIX")).getChargeId();

        ChargeDto paid = service.pay(chargeId, true, true, false);

        assertEquals("PAID", paid.getStatus());
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertTrue(paid.getTransactionId().startsWith("TX-"));
        assertTrue(paid.getInvoiceNumber().startsWith("NFP-"));
        PartnerEvent event = lastEvent(1);
        assertEquals(PartnerEventType.CHARGE_PAID, event.getType());
        assertEquals(code(), event.getReservationCode());
        assertEquals(chargeId, event.getCharge().getChargeId());
        assertEquals("PIX", event.getCharge().getMethod());
        assertEquals(paid.getTransactionId(), event.getCharge().getTransactionId());
        assertEquals("2026-12-06T12:00:00Z", event.getCharge().getPaidAt());
        assertEquals(paid.getInvoiceNumber(), event.getCharge().getInvoiceNumber());
        assertError(9017, () -> service.pay(chargeId, true, true, false));
    }

    @Test
    public void invoiceLaterIsAnnouncedOnce() {
        String chargeId = service.request(code(), request("PIX")).getChargeId();
        assertError(9018, () -> service.issueInvoice(chargeId));
        service.pay(chargeId, true, false, false);
        assertNull(stored.get().getInvoiceNumber());

        service.issueInvoice(chargeId);
        service.issueInvoice(chargeId);

        assertEquals(PartnerEventType.INVOICE_ISSUED, lastEvent(2).getType());
        assertNotNull(stored.get().getInvoiceNumber());
    }

    @Test
    public void refusalReleasesTheSeats() {
        String chargeId = service.request(code(), request("CREDIT_CARD")).getChargeId();

        assertEquals("REFUSED", service.pay(chargeId, false, true, false).getStatus());

        assertEquals(ReservationStatus.RELEASED, reservation.getStatus());
        assertEquals(PartnerEventType.CHARGE_REFUSED, lastEvent(1).getType());
    }

    @Test
    public void paymentAfterTheHoldTimeIsRefusedUnlessLate() {
        String chargeId = service.request(code(), request("PIX")).getChargeId();
        service.clock = Clock.fixed(NOW.plusSeconds(600), ZoneOffset.UTC);

        assertError(9016, () -> service.pay(chargeId, true, true, false));

        ChargeDto late = service.pay(chargeId, true, false, true);
        assertEquals("PAID", late.getStatus());
        assertEquals("seats not sold on a late payment", ReservationStatus.RESERVED, reservation.getStatus());
        assertEquals(PartnerEventType.CHARGE_PAID, lastEvent(1).getType());
    }

    /*a PIX paid after the charge expired (the money arrives anyway): only as a late payment, seats not sold*/
    @Test
    public void expiredChargeOnlyAcceptsALatePayment() {
        String chargeId = service.request(code(), request("PIX")).getChargeId();
        service.clock = Clock.fixed(NOW.plusSeconds(600), ZoneOffset.UTC);
        reservation.expire(java.time.LocalDateTime.ofInstant(NOW.plusSeconds(600), ZoneOffset.UTC));
        assertTrue(service.expireWith(reservation));

        assertError(9016, () -> service.pay(chargeId, true, true, false));
        assertError(9017, () -> service.pay(chargeId, false, true, true));
        assertEquals("PAID", service.pay(chargeId, true, false, true).getStatus());
        assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());
        assertEquals("CHARGE_EXPIRED, then CHARGE_PAID", PartnerEventType.CHARGE_PAID, lastEvent(2).getType());
        assertError(9017, () -> service.pay(chargeId, true, false, true));
    }

    @Test
    public void refundOnlyOfAPaidChargeAndOnce() {
        assertError(9013, () -> service.refund(code()));
        String chargeId = service.request(code(), request("PIX")).getChargeId();
        assertError(9015, () -> service.refund(code()));
        service.pay(chargeId, true, false, false);

        assertEquals("REFUNDED", service.refund(code()).getStatus());
        assertEquals("REFUNDED", service.refund(code()).getStatus());

        assertEquals(PartnerEventType.CHARGE_REFUNDED, lastEvent(2).getType());
        assertNotNull(stored.get().getRefundedAt());
    }

    /*spec 018, R4: the partner cancels the invoice of a refunded charge and announces it once*/
    @Test
    public void refundCancelsTheInvoiceAndAnnouncesIt() {
        String chargeId = service.request(code(), request("CREDIT_CARD")).getChargeId();
        String invoice = service.pay(chargeId, true, true, false).getInvoiceNumber();

        ChargeDto refunded = service.refund(code());
        service.refund(code());

        assertEquals(NOW_LOCAL, refunded.getInvoiceCanceledAt());
        assertEquals(invoice, refunded.getInvoiceNumber());
        ArgumentCaptor<PartnerEvent> events = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(service.events, times(3)).publishAfterCommit(events.capture());
        assertEquals(PartnerEventType.CHARGE_REFUNDED, events.getAllValues().get(1).getType());
        PartnerEvent canceled = events.getAllValues().get(2);
        assertEquals(PartnerEventType.INVOICE_CANCELED, canceled.getType());
        assertEquals(chargeId, canceled.getCharge().getChargeId());
        assertEquals(invoice, canceled.getCharge().getInvoiceNumber());
    }

    @Test
    public void invoiceIssuedAfterTheRefundIsBornCanceled() {
        String chargeId = service.request(code(), request("PIX")).getChargeId();
        service.pay(chargeId, true, false, false);
        assertNull(service.refund(code()).getInvoiceCanceledAt());

        ChargeDto issued = service.issueInvoice(chargeId);

        assertNotNull(issued.getInvoiceNumber());
        assertEquals(NOW_LOCAL, issued.getInvoiceCanceledAt());
        ArgumentCaptor<PartnerEvent> events = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(service.events, times(4)).publishAfterCommit(events.capture());
        assertEquals(PartnerEventType.INVOICE_ISSUED, events.getAllValues().get(2).getType());
        assertEquals(PartnerEventType.INVOICE_CANCELED, events.getAllValues().get(3).getType());
    }

    @Test
    public void pendingChargeExpiresWithTheReservation() {
        service.request(code(), request("PIX"));
        ReservationService reservations = new ReservationService();
        reservations.reservationRepository = service.reservationRepository;
        reservations.events = service.events;
        reservations.charges = service;
        reservations.clock = Clock.fixed(NOW.plusSeconds(600), ZoneOffset.UTC);
        service.clock = reservations.clock;

        assertTrue(reservations.expire(code()));

        assertEquals(ChargeStatus.EXPIRED, stored.get().getStatus());
        assertEquals("only CHARGE_EXPIRED, no RESERVATION_EXPIRED", PartnerEventType.CHARGE_EXPIRED, lastEvent(1).getType());
    }

    @Test
    public void unknownCharge() {
        assertError(9013, () -> service.pay("nope", true, true, false));
        assertError(9013, () -> service.get(code()));
    }
}
