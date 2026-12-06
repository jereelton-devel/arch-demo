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
import com.huntercodexs.cinegate.order.dto.internal.PaymentEventDto;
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
    private PaymentClient paymentClient;
    private InvoiceClient invoiceClient;
    private MailerClient mailerClient;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        processed = mock(ProcessedPartnerEventRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        paymentClient = mock(PaymentClient.class);
        invoiceClient = mock(InvoiceClient.class);
        mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoiceClient.issue(anyString(), any(), any(), any(), isNull())).thenReturn(InvoiceNumber.of("SIM-2026-ABCDEF12"));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        settlement = settlement(repository, partnerClient, paymentClient, invoiceClient, mailerClient, NOW.plusMinutes(2));
        service = new OrderEventService();
        service.repository = repository;
        service.processedEvents = processed;
        service.settlement = settlement;
        service.mailerClient = mailerClient;
    }

    private OrderEntity stored(OrderEntity order) {
        when(repository.findByPublicId(order.getPublicId())).thenReturn(Optional.of(order));
        return order;
    }

    private static PaymentEventDto payment(long paymentId, String status) {
        PaymentEventDto event = new PaymentEventDto();
        event.setPaymentId(uuid(paymentId));
        event.setOrderId(uuid(3));
        event.setStatus(status);
        return event;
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

    /* ---------- payment events ---------- */

    @Test
    public void approvedPixConfirmsTheSeatsAndCompletesTheOrder() {
        OrderEntity order = stored(pixPending(3L));

        assertEquals("PAID", service.onPaymentEvent(uuid(3), payment(13L, "APPROVED")).getStatus());

        verify(partnerClient).confirm(PARTNER, CODE);
        assertEquals(InvoiceNumber.of("SIM-2026-ABCDEF12"), order.getInvoiceNumber());
        assertTrue(order.isTicketsSent());
        assertEquals(2, order.getTickets().size());
    }

    @Test
    public void repeatedApprovalOnlyCompletesWhatIsMissing() {
        OrderEntity order = stored(pixPending(3L));
        when(invoiceClient.issue(anyString(), any(), any(), any(), isNull())).thenThrow(new ApiException(ApiError.INVOICE_SERVICE_FAIL));
        assertError(5012, () -> service.onPaymentEvent(uuid(3), payment(13L, "APPROVED")));
        assertEquals(OrderStatus.PAID, order.getStatus());

        reset(invoiceClient);
        when(invoiceClient.issue(anyString(), any(), any(), any(), isNull())).thenReturn(InvoiceNumber.of("SIM-2026-ABCDEF12"));
        service.onPaymentEvent(uuid(3), payment(13L, "APPROVED"));
        service.onPaymentEvent(uuid(3), payment(13L, "APPROVED"));

        verify(partnerClient, times(1)).confirm(PARTNER, CODE);
        verify(invoiceClient, times(1)).issue(anyString(), any(), any(), any(), isNull());
        verify(mailerClient, times(1)).send(any(), any(), any());
    }

    @Test
    public void partnerUnreachableIsRetriedUntilTheTolerance() {
        OrderEntity order = stored(pixPending(3L));
        doThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL)).when(partnerClient).confirm(PARTNER, CODE);

        assertError(5009, () -> service.onPaymentEvent(uuid(3), payment(13L, "APPROVED")));
        assertEquals(OrderStatus.PAYMENT_PENDING, order.getStatus());

        at(settlement, EXPIRES.plusSeconds(30));
        service.onPaymentEvent(uuid(3), payment(13L, "APPROVED"));
        assertEquals(CancelReason.RESERVATION_LOST, order.getCancelReason());
        verify(paymentClient).refund(PIX_PAYMENT);
    }

    @Test
    public void reservationLostAfterThePixIsCompensated() {
        OrderEntity order = stored(pixPending(3L));
        doThrow(new ApiException(ApiError.RESERVATION_EXPIRED)).when(partnerClient).confirm(PARTNER, CODE);

        assertEquals("CANCELED", service.onPaymentEvent(uuid(3), payment(13L, "APPROVED")).getStatus());

        assertEquals(CancelReason.RESERVATION_LOST, order.getCancelReason());
        verify(paymentClient).refund(PIX_PAYMENT);
        assertNotNull(order.getRefundedAt());
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Pedido " + uuid(3) + " cancelado"), any());
        verifyZeroInteractions(invoiceClient);
    }

    @Test
    public void pixPaidAfterTheOrderExpiredIsRefundedOnce() {
        OrderEntity order = stored(pixPending(3L));
        order.cancelFor(CancelReason.EXPIRED, NOW);

        service.onPaymentEvent(uuid(3), payment(13L, "APPROVED"));
        service.onPaymentEvent(uuid(3), payment(13L, "APPROVED"));

        assertEquals(OrderStatus.CANCELED, order.getStatus());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        verify(paymentClient, times(1)).refund(PIX_PAYMENT);
        verify(partnerClient, never()).confirm(any(), any());
    }

    @Test
    public void refusedAndExpiredPixReleaseTheSeats() {
        OrderEntity refused = stored(pixPending(3L));
        service.onPaymentEvent(uuid(3), payment(13L, "REFUSED"));
        assertEquals(CancelReason.PAYMENT_REFUSED, refused.getCancelReason());

        OrderEntity expired = stored(pixPending(4L));
        PaymentEventDto event = payment(13L, "EXPIRED");
        event.setOrderId(uuid(4));
        service.onPaymentEvent(uuid(4), event);
        assertEquals(CancelReason.EXPIRED, expired.getCancelReason());
        verify(partnerClient, times(2)).release(PARTNER, CODE);

        /*repeated: nothing else*/
        service.onPaymentEvent(uuid(4), event);
        verify(partnerClient, times(2)).release(PARTNER, CODE);
    }

    @Test
    public void invalidPaymentEvents() {
        stored(pixPending(3L));
        assertError(5017, () -> service.onPaymentEvent(uuid(3), payment(99L, "APPROVED")));
        assertError(5017, () -> service.onPaymentEvent(uuid(3), payment(13L, "PENDING")));
        assertError(5017, () -> service.onPaymentEvent(uuid(3), payment(13L, "PAGO")));
        PaymentEventDto otherOrder = payment(13L, "APPROVED");
        otherOrder.setOrderId(uuid(8));
        assertError(5017, () -> service.onPaymentEvent(uuid(3), otherOrder));
        stored(confirmed(5L));
        PaymentEventDto notPending = payment(13L, "APPROVED");
        notPending.setOrderId(null);
        assertError(5017, () -> service.onPaymentEvent(uuid(5), notPending));
        when(repository.findByPublicId(uuid(9))).thenReturn(Optional.empty());
        PaymentEventDto unknown = payment(13L, "APPROVED");
        unknown.setOrderId(null);
        assertError(5001, () -> service.onPaymentEvent(uuid(9), unknown));
        verifyZeroInteractions(partnerClient, paymentClient);
    }

    /* ---------- partner events ---------- */

    @Test
    public void reservationExpiredOrReleasedCancelsOpenOrders() {
        OrderEntity pending = pixPending(3L);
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
        verify(paymentClient).refund(PaymentId.of(uuid(11)));
        assertEquals(CancelReason.SHOWTIME_CANCELED, reserved.getCancelReason());
        assertEquals(CancelReason.CUSTOMER, canceled.getCancelReason());
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Sessão cancelada - pedido " + uuid(3)), any());
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Sessão cancelada - pedido " + uuid(4)), any());
    }

    @Test
    public void refundFailureKeepsTheRefundPending() {
        OrderEntity paid = paid(3L);
        when(repository.findByPartnerIdAndShowtimeId(PARTNER, SHOWTIME)).thenReturn(Collections.singletonList(paid));
        doThrow(new ApiException(ApiError.PAYMENT_SERVICE_FAIL)).when(paymentClient).refund(any());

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
