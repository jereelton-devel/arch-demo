package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.model.ProcessedPartnerEventEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.database.repository.ProcessedPartnerEventRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventAckDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static com.huntercodexs.cinegate.order.OrderFixtures.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class OrderEventServiceTest {

    private OrderEventService service;
    private OrderSettlement settlement;
    private OrderRepository repository;
    private ProcessedPartnerEventRepository processed;
    private PartnerIntegrationClient partnerClient;
    private MailerClient mailerClient;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        processed = mock(ProcessedPartnerEventRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        when(partnerClient.refundCharge(PARTNER, CODE)).thenReturn(charge(PartnerCharge.Status.REFUNDED));
        settlement = settlement(repository, partnerClient, mailerClient, NOW.plusMinutes(2));
        service = new OrderEventService();
        service.repository = repository;
        service.processedEvents = processed;
        service.settlement = settlement;
        service.mailerClient = mailerClient;
    }

    private OrderEntity stored(OrderEntity order) {
        when(repository.findByPartnerIdAndReservationCode(PARTNER, CODE)).thenReturn(Collections.singletonList(order));
        return order;
    }

    private static PartnerEventDto partnerEvent(String type) {
        PartnerEventDto event = new PartnerEventDto();
        event.setEventId("e1");
        event.setPartnerId(uuid(1));
        event.setType(type);
        event.setShowtimeId("1");
        event.setReservationCode("abc");
        return event;
    }

    /*CHARGE_* / INVOICE_ISSUED as CINEGATE-PARTNER-INTEGRATION forwards them (spec 026)*/
    private static PartnerEventDto chargeEvent(String type, String eventId) {
        PartnerEventDto event = partnerEvent(type);
        event.setEventId(eventId);
        PartnerEventDto.Charge charge = new PartnerEventDto.Charge();
        charge.setChargeId("c-1");
        if ("CHARGE_PAID".equals(type)) {
            charge.setMethod("PIX");
            charge.setAmount(new java.math.BigDecimal("48.00"));
            charge.setTransactionId("TX-1");
            charge.setPaidAt(NOW.plusMinutes(1));
        }
        event.setCharge(charge);
        return event;
    }

    /* ---------- charge of the partner (spec 026) ---------- */

    @Test
    public void chargePaidCompletesTheOrderWithoutConfirmingTheSeats() {
        OrderEntity order = stored(pending(3L));

        PartnerEventAckDto ack = service.onPartnerEvent(chargeEvent("CHARGE_PAID", "e1"));

        assertEquals(1, ack.getOrders());
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals("TX-1", order.getTransactionId());
        assertEquals(NOW.plusMinutes(1), order.getPaidAt());
        assertNull("the invoice of the partner may come later", order.getInvoiceNumber());
        assertTrue(order.isTicketsSent());
        assertEquals(2, order.getTickets().size());
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Seus ingressos - pedido " + uuid(3)), any());
        /*D7: the partner sold the seats together with the payment*/
        verifyZeroInteractions(partnerClient);
    }

    @Test
    public void repeatedPaymentCompletesWhatIsMissingAndKeepsTheInvoice() {
        OrderEntity order = pending(3L);
        when(mailerClient.send(any(), any(), any())).thenReturn(false);
        service.applyCharge(order, charge(PartnerCharge.Status.PAID));
        assertFalse(order.isTicketsSent());

        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        service.applyCharge(order, charge(PartnerCharge.Status.PAID));
        service.applyCharge(order, charge(PartnerCharge.Status.PAID));

        assertTrue(order.isTicketsSent());
        assertEquals(PARTNER_INVOICE, order.getInvoiceNumber());
        verify(mailerClient, times(2)).send(any(), any(), any());
        assertEquals(2, order.getTickets().size());
    }

    @Test
    public void paymentOfAConfirmedOrderWhoseChargeAnswerWasLost() {
        OrderEntity order = confirmed(3L);
        assertEquals(OrderStatus.PAID, service.applyCharge(order, charge(PartnerCharge.Status.PAID)).getStatus());
        assertEquals(CHARGE, order.getChargeId());
    }

    @Test
    public void chargePaidAfterTheOrderEndedIsRefundedOnce() {
        OrderEntity order = stored(pending(3L));
        order.cancelFor(CancelReason.EXPIRED, NOW);

        service.onPartnerEvent(chargeEvent("CHARGE_PAID", "e1"));
        service.onPartnerEvent(chargeEvent("CHARGE_PAID", "e2"));

        assertEquals(OrderStatus.CANCELED, order.getStatus());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        assertNotNull(order.getLateChargeAt());
        assertEquals("TX-1", order.getTransactionId());
        assertNotNull(order.getRefundedAt());
        verify(partnerClient, times(1)).refundCharge(PARTNER, CODE);
        assertTrue(order.getTickets().isEmpty());
    }

    /*spec 026 (D3): the partner approved after the deadline (seats not sold) before the order expired here*/
    @Test
    public void chargePaidAfterTheDeadlineExpiresTheOrderAndIsRefunded() {
        OrderEntity order = pending(3L);
        PartnerCharge late = new PartnerCharge(CHARGE, PartnerCharge.Status.PAID, ChargeMethod.PIX, null, null, null,
                "TX-LATE", EXPIRES.plusSeconds(1), null);

        service.applyCharge(order, late);

        assertEquals(OrderStatus.CANCELED, order.getStatus());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        assertNotNull(order.getLateChargeAt());
        assertEquals("TX-LATE", order.getTransactionId());
        assertNotNull(order.getRefundedAt());
        assertTrue("no tickets for seats the partner did not sell", order.getTickets().isEmpty());
        verify(partnerClient).refundCharge(PARTNER, CODE);
        verify(partnerClient).release(PARTNER, CODE);
        verify(mailerClient, never()).send(any(), eq("Seus ingressos - pedido " + uuid(3)), any());

        /*the same for a CONFIRMED order whose charge answer was lost*/
        OrderEntity confirmed = confirmed(4L);
        service.applyCharge(confirmed, late);
        assertEquals(CancelReason.EXPIRED, confirmed.getCancelReason());
        assertNotNull(confirmed.getLateChargeAt());
    }

    @Test
    public void refusedAndExpiredChargesCancelAndReleaseOnce() {
        OrderEntity refused = stored(pending(3L));
        service.onPartnerEvent(chargeEvent("CHARGE_REFUSED", "e1"));
        assertEquals(CancelReason.PAYMENT_REFUSED, refused.getCancelReason());

        OrderEntity expired = stored(pending(4L));
        service.onPartnerEvent(chargeEvent("CHARGE_EXPIRED", "e2"));
        assertEquals(CancelReason.EXPIRED, expired.getCancelReason());
        verify(partnerClient, times(2)).release(PARTNER, CODE);

        /*another delivery (new eventId) of the same outcome: nothing else*/
        assertEquals(0, service.onPartnerEvent(chargeEvent("CHARGE_EXPIRED", "e3")).getOrders());
        verify(partnerClient, times(2)).release(PARTNER, CODE);
    }

    @Test
    public void chargeRefundedConfirmsTheRefundOrRefundsAPaidOrder() {
        OrderEntity refunding = paid(3L);
        refunding.refundForCanceledShowtime(NOW);
        stored(refunding);
        service.onPartnerEvent(chargeEvent("CHARGE_REFUNDED", "e1"));
        assertNotNull(refunding.getRefundedAt());

        OrderEntity paid = stored(paid(4L));
        service.onPartnerEvent(chargeEvent("CHARGE_REFUNDED", "e2"));
        assertEquals(OrderStatus.REFUNDED, paid.getStatus());
        assertNotNull(paid.getRefundedAt());
        verifyZeroInteractions(partnerClient);
    }

    @Test
    public void invoiceOfThePartnerArrivesLater() {
        OrderEntity order = pending(3L);
        PartnerCharge withoutInvoice = new PartnerCharge(CHARGE, PartnerCharge.Status.PAID, ChargeMethod.PIX, null, null,
                null, "TX-1", NOW, null);
        service.applyCharge(order, withoutInvoice);
        stored(order);
        PartnerEventDto invoice = chargeEvent("INVOICE_ISSUED", "e1");
        invoice.getCharge().setInvoiceNumber("NFP-LATER001");

        assertEquals(1, service.onPartnerEvent(invoice).getOrders());
        assertEquals(InvoiceNumber.of("NFP-LATER001"), order.getInvoiceNumber());

        invoice.setEventId("e2");
        invoice.getCharge().setInvoiceNumber("NFP-OTHER001");
        assertEquals("the first invoice stays", 0, service.onPartnerEvent(invoice).getOrders());
    }

    /*spec 018, R4: the partner canceled the invoice of the refunded charge*/
    @Test
    public void invoiceCanceledByThePartnerIsKeptOnce() {
        OrderEntity order = stored(paid(3L));
        order.refundForCanceledShowtime(NOW);
        order.refunded(NOW);
        PartnerEventDto canceled = chargeEvent("INVOICE_CANCELED", "e1");
        canceled.getCharge().setInvoiceNumber(PARTNER_INVOICE.value());
        canceled.setOccurredAt(NOW.plusSeconds(5));

        assertEquals(1, service.onPartnerEvent(canceled).getOrders());
        assertEquals("when the partner canceled it", NOW.plusSeconds(5), order.getInvoiceCanceledAt());
        assertEquals(OrderStatus.REFUNDED, order.getStatus());

        canceled.setEventId("e2");
        assertEquals("already canceled", 0, service.onPartnerEvent(canceled).getOrders());
    }

    @Test
    public void cancellationOfAnotherInvoiceIsAcceptedAndIgnored() {
        OrderEntity order = stored(paid(3L));
        PartnerEventDto canceled = chargeEvent("INVOICE_CANCELED", "e1");
        canceled.getCharge().setInvoiceNumber("NFP-OTHER001");

        assertEquals(0, service.onPartnerEvent(canceled).getOrders());
        assertNull(order.getInvoiceCanceledAt());
        verify(processed).save(any());
    }

    @Test
    public void chargeOfAnotherChargeIdIsIgnored() {
        OrderEntity order = pending(3L);
        PartnerCharge other = new PartnerCharge(ChargeId.of("c-9"), PartnerCharge.Status.PAID, ChargeMethod.PIX, null,
                null, null, "TX-9", NOW, null);
        assertEquals(OrderStatus.PAYMENT_PENDING, service.applyCharge(order, other).getStatus());
    }

    @Test
    public void invalidChargeEvents() {
        PartnerEventDto noCharge = chargeEvent("CHARGE_PAID", "e1");
        noCharge.setCharge(null);
        assertError(5017, () -> service.onPartnerEvent(noCharge));
        PartnerEventDto badMethod = chargeEvent("CHARGE_PAID", "e1");
        badMethod.getCharge().setMethod("BOLETO");
        assertError(5017, () -> service.onPartnerEvent(badMethod));
        assertError(5017, () -> service.onPartnerEvent(chargeEvent("INVOICE_ISSUED", "e1")));
        assertError(5017, () -> service.onPartnerEvent(chargeEvent("INVOICE_CANCELED", "e1")));
        verify(processed, never()).save(any());
    }

    /* ---------- partner events ---------- */

    @Test
    public void reservationExpiredOrReleasedCancelsOpenOrders() {
        OrderEntity pending = pending(3L);
        OrderEntity paid = paid(4L);
        when(repository.findByPartnerIdAndReservationCode(PARTNER, CODE)).thenReturn(Arrays.asList(pending, paid));

        PartnerEventAckDto ack = service.onPartnerEvent(partnerEvent("RESERVATION_EXPIRED"));

        assertEquals("PROCESSED", ack.getStatus());
        assertEquals(1, ack.getOrders());
        assertEquals(CancelReason.EXPIRED, pending.getCancelReason());
        assertEquals(OrderStatus.PAID, paid.getStatus());
        verify(partnerClient, never()).release(any(), any());
        verify(processed).save(any(ProcessedPartnerEventEntity.class));

        OrderEntity reserved = reserved(5L);
        when(repository.findByPartnerIdAndReservationCode(PARTNER, CODE)).thenReturn(Collections.singletonList(reserved));
        PartnerEventDto released = partnerEvent("RESERVATION_RELEASED");
        released.setEventId("e2");
        service.onPartnerEvent(released);
        assertEquals(CancelReason.PARTNER_RELEASED, reserved.getCancelReason());
    }

    @Test
    public void showtimeCanceledRefundsPaidOrders() {
        OrderEntity paid = paid(3L);
        OrderEntity reserved = reserved(4L);
        OrderEntity canceled = reserved(5L);
        canceled.cancel(NOW);
        when(repository.findByPartnerIdAndShowtimeId(PARTNER, SHOWTIME)).thenReturn(Arrays.asList(paid, reserved, canceled));

        PartnerEventAckDto ack = service.onPartnerEvent(partnerEvent("SHOWTIME_CANCELED"));

        assertEquals(2, ack.getOrders());
        assertEquals(OrderStatus.REFUNDED, paid.getStatus());
        assertNotNull(paid.getRefundedAt());
        verify(partnerClient).refundCharge(PARTNER, CODE);
        assertEquals(CancelReason.SHOWTIME_CANCELED, reserved.getCancelReason());
        assertEquals(CancelReason.CUSTOMER, canceled.getCancelReason());
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Sessão cancelada - pedido " + uuid(3)), any());
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Sessão cancelada - pedido " + uuid(4)), any());
    }

    @Test
    public void refundFailureKeepsTheRefundPending() {
        OrderEntity paid = paid(3L);
        when(repository.findByPartnerIdAndShowtimeId(PARTNER, SHOWTIME)).thenReturn(Collections.singletonList(paid));
        when(partnerClient.refundCharge(any(), any())).thenThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL));

        assertEquals("PROCESSED", service.onPartnerEvent(partnerEvent("SHOWTIME_CANCELED")).getStatus());

        assertEquals(OrderStatus.REFUNDED, paid.getStatus());
        assertTrue(paid.isRefundPending());
    }

    @Test
    public void repeatedEventIsIgnored() {
        when(processed.existsByPartnerIdAndEventId(PARTNER, "e1")).thenReturn(true);
        assertEquals("DUPLICATE", service.onPartnerEvent(partnerEvent("SHOWTIME_CANCELED")).getStatus());
        verify(repository, never()).findByPartnerIdAndShowtimeId(any(), any());

        reset(processed);
        when(processed.save(any())).thenThrow(new DataIntegrityViolationException("uk"));
        assertEquals("DUPLICATE", service.onPartnerEvent(partnerEvent("SEATS_CHANGED")).getStatus());
    }

    @Test
    public void seatsChangedOnlyInforms() {
        PartnerEventAckDto ack = service.onPartnerEvent(partnerEvent("SEATS_CHANGED"));
        assertEquals(0, ack.getOrders());
        verify(repository, never()).save(any());
    }

    @Test
    public void invalidPartnerEvents() {
        assertError(5017, () -> service.onPartnerEvent(partnerEvent("SOLD_OUT")));
        PartnerEventDto noCode = partnerEvent("RESERVATION_EXPIRED");
        noCode.setReservationCode(null);
        assertError(5017, () -> service.onPartnerEvent(noCode));
        PartnerEventDto noShowtime = partnerEvent("SHOWTIME_CANCELED");
        noShowtime.setShowtimeId(null);
        assertError(5017, () -> service.onPartnerEvent(noShowtime));
        verify(processed, never()).save(any());
    }
}
