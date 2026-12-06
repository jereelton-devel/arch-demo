package com.huntercodexs.cinegate.order.job;

import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.CancelReason;
import com.huntercodexs.cinegate.order.domain.InvoiceNumber;
import com.huntercodexs.cinegate.order.domain.OrderStatus;
import com.huntercodexs.cinegate.order.domain.PaymentId;
import com.huntercodexs.cinegate.order.domain.PaymentResult;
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
    private PaymentClient paymentClient;
    private OrderSettlement settlement;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        paymentClient = mock(PaymentClient.class);
        InvoiceClient invoiceClient = mock(InvoiceClient.class);
        MailerClient mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoiceClient.issue(anyString(), any(), any(), any(), isNull()))
                .thenReturn(InvoiceNumber.of("SIM-2026-ABCDEF12"));
        settlement = settlement(repository, partnerClient, paymentClient, invoiceClient, mailerClient, LATER);
        OrderEventService events = new OrderEventService();
        ReflectionTestUtils.setField(events, "repository", repository);
        ReflectionTestUtils.setField(events, "settlement", settlement);
        ReflectionTestUtils.setField(events, "mailerClient", mailerClient);
        job = new OrderReconciliationJob();
        job.repository = repository;
        job.settlement = settlement;
        job.events = events;
        job.paymentClient = paymentClient;
    }

    private void pending(OrderEntity... orders) {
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

    @Test
    public void lostPixCallbackIsRecovered() {
        at(settlement, NOW.plusMinutes(3));
        OrderEntity order = pixPending(3L);
        pending(order);
        when(paymentClient.find(PIX_PAYMENT)).thenReturn(PaymentResult.of(PIX_PAYMENT, PaymentResult.Status.APPROVED));

        assertEquals(1, job.reconcile());

        assertEquals(OrderStatus.PAID, order.getStatus());
        verify(partnerClient).confirm(PARTNER, CODE);
    }

    @Test
    public void pixStillPendingWaitsUntilTheToleranceEnds() {
        OrderEntity order = pixPending(3L);
        pending(order);
        when(paymentClient.find(PIX_PAYMENT)).thenReturn(PaymentResult.of(PIX_PAYMENT, PaymentResult.Status.PENDING));

        at(settlement, EXPIRES.plusSeconds(10));
        assertEquals(0, job.reconcile());
        assertEquals(OrderStatus.PAYMENT_PENDING, order.getStatus());

        at(settlement, EXPIRES.plusSeconds(30));
        assertEquals(1, job.reconcile());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        verify(partnerClient).release(PARTNER, CODE);
    }

    @Test
    public void pendingRefundsAreRetried() {
        OrderEntity order = paid(3L);
        order.refundForCanceledShowtime(NOW);
        when(repository.findByRefundRequestedAtIsNotNullAndRefundedAtIsNull()).thenReturn(Collections.singletonList(order));

        assertEquals(1, job.reconcile());

        verify(paymentClient).refund(PaymentId.of(uuid(11)));
        assertFalse(order.isRefundPending());
    }

    @Test
    public void oneFailureDoesNotStopTheOthers() {
        OrderEntity unreachable = pixPending(3L);
        OrderEntity refused = pixPending(4L);
        ReflectionTestUtils.setField(refused, "paymentId", PaymentId.of(uuid(14)));
        pending(unreachable, refused);
        when(paymentClient.find(PIX_PAYMENT)).thenThrow(new ApiException(ApiError.PAYMENT_SERVICE_FAIL));
        when(paymentClient.find(PaymentId.of(uuid(14)))).thenReturn(PaymentResult.of(PaymentId.of(uuid(14)), PaymentResult.Status.REFUSED));

        assertEquals(1, job.reconcile());

        assertEquals(OrderStatus.PAYMENT_PENDING, unreachable.getStatus());
        assertEquals(CancelReason.PAYMENT_REFUSED, refused.getCancelReason());
    }
}
