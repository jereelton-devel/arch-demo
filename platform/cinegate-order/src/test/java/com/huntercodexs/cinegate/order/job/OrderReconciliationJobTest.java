package com.huntercodexs.cinegate.order.job;

import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.CancelReason;
import com.huntercodexs.cinegate.order.domain.ChargeMethod;
import com.huntercodexs.cinegate.order.domain.InvoiceNumber;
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
    private MailerClient mailerClient;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        mailerClient = mock(MailerClient.class);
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
        job.jobLock = mock(JobLock.class);
        when(job.jobLock.tryLock(OrderReconciliationJob.LOCK)).thenReturn(true);
    }

    /*paid in the partner, tickets e-mail not sent (MAILER failed)*/
    private static OrderEntity paidWithoutTickets(long id) {
        OrderEntity order = pending(id);
        order.markPaid(charge(PartnerCharge.Status.PAID), NOW);
        return order;
    }

    private static PartnerCharge chargeWith(PartnerCharge.Status status, InvoiceNumber invoice, LocalDateTime canceledAt) {
        return new PartnerCharge(CHARGE, status, ChargeMethod.PIX, null, null, EXPIRES, "TX-1", NOW.plusMinutes(1),
                invoice, canceledAt);
    }

    private void invoicePending(LocalDateTime now, OrderEntity... orders) {
        when(repository.findInvoicePending(OrderStatus.PAID, now.minusSeconds(300), now.minusSeconds(600)))
                .thenReturn(Arrays.asList(orders));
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

    /* ---------------- spec 018: after-sale consistency ---------------- */

    /*R2 (bug: the reconciliation never sent the tickets e-mail again after a MAILER failure)*/
    @Test
    public void ticketsEmailThatFailedIsSentAgain() {
        OrderEntity order = paidWithoutTickets(3L);
        when(repository.findByStatusAndTicketsSentFalseAndTicketsMailAttemptsLessThanAndUpdatedAtLessThanEqual(
                OrderStatus.PAID, 10, LATER.minusSeconds(60))).thenReturn(Collections.singletonList(order));
        when(mailerClient.send(any(), any(), any())).thenReturn(false).thenReturn(true);

        assertEquals(0, job.reconcile());
        assertFalse(order.isTicketsSent());
        assertEquals(1, order.getTicketsMailAttempts());

        assertEquals(1, job.reconcile());
        assertTrue(order.isTicketsSent());
        verify(mailerClient, times(2)).send(eq(order.getUserId()), any(), any());
    }

    @Test
    public void ticketsEmailStopsAtTheAttemptLimit() {
        ReflectionTestUtils.setField(settlement, "ticketsMailMaxAttempts", 2);
        OrderEntity order = paidWithoutTickets(3L);
        when(mailerClient.send(any(), any(), any())).thenReturn(false);

        settlement.completePaid(order);
        settlement.completePaid(order);

        assertEquals(2, order.getTicketsMailAttempts());
        assertFalse(order.isTicketsSent());
        assertEquals(OrderStatus.PAID, order.getStatus());
        job.reconcile();
        verify(repository).findByStatusAndTicketsSentFalseAndTicketsMailAttemptsLessThanAndUpdatedAtLessThanEqual(
                OrderStatus.PAID, 2, LATER.minusSeconds(60));
    }

    /*R3: the INVOICE_ISSUED event was lost; the charge in the partner tells the invoice*/
    @Test
    public void lostInvoiceIsRecoveredFromTheCharge() {
        OrderEntity order = paidWithoutTickets(3L);
        order.markTicketsSent(NOW);
        invoicePending(LATER, order);
        when(partnerClient.charge(PARTNER, CODE)).thenReturn(chargeWith(PartnerCharge.Status.PAID, PARTNER_INVOICE, null));

        assertEquals(1, job.reconcile());

        assertEquals(PARTNER_INVOICE, order.getInvoiceNumber());
        assertEquals(LATER, order.getInvoiceCheckedAt());
        assertFalse(order.isInvoiceOverdue());
        verify(repository).save(order);
    }

    @Test
    public void invoiceStillMissingIsOverdueAfterTheMaximumWait() {
        OrderEntity order = paidWithoutTickets(3L);
        when(partnerClient.charge(PARTNER, CODE)).thenReturn(chargeWith(PartnerCharge.Status.PAID, null, null));

        LocalDateTime beforeTheEnd = NOW.plusMinutes(1).plusSeconds(86399);
        at(settlement, beforeTheEnd);
        invoicePending(beforeTheEnd, order);
        assertEquals(0, job.reconcile());
        assertEquals(beforeTheEnd, order.getInvoiceCheckedAt());
        assertFalse(order.isInvoiceOverdue());

        LocalDateTime end = NOW.plusMinutes(1).plusSeconds(86400);
        at(settlement, end);
        invoicePending(end, order);
        assertEquals(1, job.reconcile());
        assertTrue(order.isInvoiceOverdue());
        assertEquals(end, order.getInvoiceOverdueAt());

        /*a late INVOICE_ISSUED still attaches the invoice and clears the mark*/
        assertTrue(order.attachInvoice(PARTNER_INVOICE, end));
        assertFalse(order.isInvoiceOverdue());
    }

    @Test
    public void partnerUnreachableOnlyRecordsTheLookup() {
        OrderEntity order = paidWithoutTickets(3L);
        invoicePending(LATER, order);
        when(partnerClient.charge(PARTNER, CODE)).thenThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL));

        assertEquals(0, job.reconcile());

        assertEquals(LATER, order.getInvoiceCheckedAt());
        assertNull(order.getInvoiceNumber());
        assertFalse(order.isInvoiceOverdue());
    }

    /*R4: the INVOICE_CANCELED event was lost; the refunded charge tells the canceled invoice*/
    @Test
    public void lostInvoiceCancellationIsRecoveredFromTheCharge() {
        OrderEntity order = paid(3L);
        order.refundForCanceledShowtime(NOW);
        order.refunded(NOW);
        assertTrue(order.isInvoicePending());
        invoicePending(LATER, order);
        LocalDateTime canceledAt = NOW.plusSeconds(5);
        when(partnerClient.charge(PARTNER, CODE))
                .thenReturn(chargeWith(PartnerCharge.Status.REFUNDED, PARTNER_INVOICE, canceledAt));

        assertEquals(1, job.reconcile());

        assertEquals(canceledAt, order.getInvoiceCanceledAt());
        assertFalse(order.isInvoicePending());
    }

    @Test
    public void cancellationOfAnotherInvoiceIsIgnored() {
        OrderEntity order = paid(3L);
        order.refundForCanceledShowtime(NOW);
        order.refunded(NOW);
        invoicePending(LATER, order);
        when(partnerClient.charge(PARTNER, CODE)).thenReturn(
                chargeWith(PartnerCharge.Status.REFUNDED, InvoiceNumber.of("NFP-OTHER001"), NOW.plusSeconds(5)));

        assertEquals(0, job.reconcile());
        assertNull(order.getInvoiceCanceledAt());
    }

    /*R5: only the replica with the lock runs the round, and frees it even after a failure*/
    @Test
    public void runsOnlyWithTheLockAndFreesIt() {
        when(job.jobLock.tryLock(OrderReconciliationJob.LOCK)).thenReturn(false);
        job.run();
        verifyZeroInteractions(repository);
        verify(job.jobLock, never()).unlock(any());

        when(job.jobLock.tryLock(OrderReconciliationJob.LOCK)).thenReturn(true);
        when(repository.findByStatusInAndExpiresAtLessThanEqual(any(), any()))
                .thenThrow(new IllegalStateException("database down"));
        try {
            job.run();
        } catch (IllegalStateException expected) {
            // the round fails; the lock is freed anyway
        }
        verify(job.jobLock).unlock(OrderReconciliationJob.LOCK);
    }
}
