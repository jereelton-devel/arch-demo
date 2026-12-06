package com.huntercodexs.cinegate.order.job;

import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.CancelReason;
import com.huntercodexs.cinegate.order.domain.OrderStatus;
import com.huntercodexs.cinegate.order.domain.PartnerCharge;
import com.huntercodexs.cinegate.order.domain.ReservationCode;
import com.huntercodexs.cinegate.order.service.OrderEventService;
import com.huntercodexs.cinegate.order.service.OrderSettlement;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.anyString;
import static com.huntercodexs.cinegate.order.OrderFixtures.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class OrderReconciliationJobTest {

    private static final LocalDateTime LATER = EXPIRES.plusMinutes(1);

    private OrderReconciliationJob job;
    private OrderRepository repository;
    private PartnerIntegrationClient partnerClient;
    private OrderSettlement settlement;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        MailerClient mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        settlement = settlement(repository, partnerClient, mailerClient, LATER);
        OrderEventService events = new OrderEventService();
        ReflectionTestUtils.setField(events, "repository", repository);
        ReflectionTestUtils.setField(events, "settlement", settlement);
        ReflectionTestUtils.setField(events, "mailerClient", mailerClient);
        job = new OrderReconciliationJob();
        job.repository = repository;
        job.settlement = settlement;
        job.events = events;
        job.partnerClient = partnerClient;
    }

    private void pendingOrders(OrderEntity... orders) {
        when(repository.findByStatusAndUpdatedAtLessThanEqual(eq(OrderStatus.PAYMENT_PENDING), any()))
                .thenReturn(Arrays.asList(orders));
    }

    @Test
    public void expiredReservationsAreCanceledAndReleased() {
        OrderEntity reserved = reserved(3L);
        OrderEntity confirmed = confirmed(4L);
        when(repository.findByStatusInAndExpiresAtLessThanEqual(
                Arrays.asList(OrderStatus.RESERVED, OrderStatus.CONFIRMED), LATER)).thenReturn(Arrays.asList(reserved, confirmed));

        assertEquals(2, job.reconcile());

        assertEquals(CancelReason.EXPIRED, reserved.getCancelReason());
        assertEquals(CancelReason.EXPIRED, confirmed.getCancelReason());
        verify(partnerClient, times(2)).release(PARTNER, CODE);
    }

    /*spec 026: a lost CHARGE_PAID event is recovered by reading the charge in the partner*/
    @Test
    public void lostChargeEventIsRecovered() {
        at(settlement, NOW.plusMinutes(3));
        OrderEntity order = pending(3L);
        pendingOrders(order);
        when(partnerClient.charge(PARTNER, CODE)).thenReturn(charge(PartnerCharge.Status.PAID));

        assertEquals(1, job.reconcile());

        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals("TX-1", order.getTransactionId());
        assertEquals(PARTNER_INVOICE, order.getInvoiceNumber());
        assertTrue(order.isTicketsSent());
    }

    @Test
    public void chargeStillPendingWaitsUntilTheToleranceEnds() {
        OrderEntity order = pending(3L);
        pendingOrders(order);
        when(partnerClient.charge(PARTNER, CODE)).thenReturn(charge(PartnerCharge.Status.PENDING));

        at(settlement, EXPIRES.plusSeconds(10));
        assertEquals(0, job.reconcile());
        assertEquals(OrderStatus.PAYMENT_PENDING, order.getStatus());

        at(settlement, EXPIRES.plusSeconds(30));
        assertEquals(1, job.reconcile());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        verify(partnerClient).release(PARTNER, CODE);
    }

    @Test
    public void chargeUnknownInThePartnerExpiresAfterTheTolerance() {
        OrderEntity order = pending(3L);
        pendingOrders(order);
        when(partnerClient.charge(PARTNER, CODE)).thenThrow(new ApiException(ApiError.CHARGE_NOT_FOUND));

        at(settlement, EXPIRES.plusSeconds(10));
        assertEquals(0, job.reconcile());
        at(settlement, EXPIRES.plusSeconds(30));
        assertEquals(1, job.reconcile());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
    }

    @Test
    public void pendingRefundsAreAskedAgainUntilThePartnerRefunds() {
        OrderEntity order = paid(3L);
        order.refundForCanceledShowtime(NOW);
        when(repository.findByRefundRequestedAtIsNotNullAndRefundedAtIsNull()).thenReturn(Collections.singletonList(order));
        when(partnerClient.refundCharge(PARTNER, CODE)).thenReturn(charge(PartnerCharge.Status.PAID))
                .thenReturn(charge(PartnerCharge.Status.REFUNDED));

        assertEquals("partner still processing", 0, job.reconcile());
        assertTrue(order.isRefundPending());
        assertEquals(1, job.reconcile());
        assertFalse(order.isRefundPending());
        verify(partnerClient, times(2)).refundCharge(PARTNER, CODE);
    }

    @Test
    public void oneFailureDoesNotStopTheOthers() {
        OrderEntity unreachable = pending(3L);
        OrderEntity refused = pending(4L);
        ReservationCode other = ReservationCode.of("def");
        ReflectionTestUtils.setField(refused, "reservationCode", other);
        pendingOrders(unreachable, refused);
        when(partnerClient.charge(PARTNER, CODE)).thenThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL));
        when(partnerClient.charge(PARTNER, other)).thenReturn(charge(PartnerCharge.Status.REFUSED));

        assertEquals(1, job.reconcile());

        assertEquals(OrderStatus.PAYMENT_PENDING, unreachable.getStatus());
        assertEquals(CancelReason.PAYMENT_REFUSED, refused.getCancelReason());
    }
}
