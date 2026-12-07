package com.huntercodexs.cinegate.order.database.model;

import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.domain.*;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static com.huntercodexs.cinegate.order.OrderFixtures.CHARGE;
import static com.huntercodexs.cinegate.order.OrderFixtures.charge;
import static com.huntercodexs.cinegate.order.OrderFixtures.paid;
import static com.huntercodexs.cinegate.order.OrderFixtures.pending;
import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.junit.Assert.*;

public class OrderEntityTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);
    private static final LocalDateTime EXPIRES = NOW.plusMinutes(10);
    private static final SeatSelection SEATS = SeatSelection.of(Arrays.asList("F7", "F8"));


    /* ---------- after-sale (spec 018) ---------- */

    @Test
    public void invoiceCancellationOnlyForTheOrderInvoiceAndOnce() {
        OrderEntity order = paid(3L);
        LocalDateTime at = LocalDateTime.of(2026, 12, 3, 13, 0);
        assertFalse("not refunded: nothing pending", order.isInvoicePending());
        order.refundForCanceledShowtime(at);
        order.refunded(at);
        assertTrue(order.isInvoicePending());
        assertEquals(at, order.invoiceWaitSince());

        assertFalse(order.cancelInvoice(InvoiceNumber.of("NFP-OTHER001"), at, at));
        assertFalse(order.cancelInvoice(null, at, at));
        assertTrue(order.cancelInvoice(order.getInvoiceNumber(), null, at));
        assertEquals("no time told: now", at, order.getInvoiceCanceledAt());
        assertFalse(order.cancelInvoice(order.getInvoiceNumber(), at.plusHours(1), at.plusHours(1)));
        assertFalse(order.isInvoicePending());
    }

    @Test
    public void invoiceOverdueOnlyWhilePendingAndClearedByTheInvoice() {
        OrderEntity order = pending(3L);
        order.markPaid(charge(PartnerCharge.Status.PAID), LocalDateTime.of(2026, 12, 3, 12, 1));
        LocalDateTime at = LocalDateTime.of(2026, 12, 4, 12, 1);
        assertTrue(order.isInvoicePending());
        assertEquals(order.getPaidAt(), order.invoiceWaitSince());

        order.invoiceChecked(at);
        assertEquals(at, order.getInvoiceCheckedAt());
        assertTrue(order.markInvoiceOverdue(at));
        assertFalse("once", order.markInvoiceOverdue(at.plusHours(1)));
        assertTrue(order.isInvoiceOverdue());

        assertTrue(order.attachInvoice(InvoiceNumber.of("NFP-LATE0001"), at.plusHours(2)));
        assertFalse(order.isInvoiceOverdue());
        assertFalse(order.markInvoiceOverdue(at.plusHours(3)));
    }

    @Test
    public void ticketsMailFailureOnlyForAPaidOrderNotEmailed() {
        OrderEntity order = pending(3L);
        LocalDateTime at = LocalDateTime.of(2026, 12, 3, 12, 1);
        try {
            order.ticketsMailFailed(at);
            fail("not paid");
        } catch (IllegalStateException expected) {
            // only for a PAID order
        }
        order.markPaid(charge(PartnerCharge.Status.PAID), at);
        assertEquals(1, order.ticketsMailFailed(at));
        assertEquals(2, order.ticketsMailFailed(at.plusMinutes(1)));
        assertEquals(at.plusMinutes(1), order.getUpdatedAt());
        order.markTicketsSent(at.plusMinutes(2));
        try {
            order.ticketsMailFailed(at.plusMinutes(3));
            fail("already e-mailed");
        } catch (IllegalStateException expected) {
            // nothing to retry
        }
    }

    private OrderEntity order;

    static Showtime showtime() {
        return new Showtime(ShowtimeId.of("1"), "Filme", LocalDateTime.of(2026, 12, 4, 19, 0), Money.of("32"),
                Arrays.asList(new TicketType(TicketTypeCode.of("INTEIRA"), "Inteira", Money.of("32")),
                        new TicketType(TicketTypeCode.of("MEIA_ESTUDANTE"), "Meia estudante", Money.of("16")),
                        new TicketType(TicketTypeCode.of("CRIANCA"), "Crianca", Money.of("16"))),
                new HashSet<>(SEATS.seats()));
    }

    static OrderEntity reserved() {
        return OrderEntity.reserve(UserId.of(uuid(7)), PartnerId.of(uuid(1)), showtime(),
                new Reservation(ReservationCode.of("abc"), SEATS, EXPIRES), OrderKey.of("key-1"), NOW);
    }

    static ItemChoice choice(String seat, String type) {
        return new ItemChoice(SeatCode.of(seat), TicketTypeCode.of(type));
    }

    static OrderEntity confirmed() {
        OrderEntity order = reserved();
        order.chooseTickets(2, Arrays.asList(choice("F7", "INTEIRA"), choice("F8", "MEIA_ESTUDANTE")), NOW);
        order.confirm(NOW);
        return order;
    }

    @Before
    public void setUp() {
        order = reserved();
    }

    @Test
    public void reserveCopiesTheShowtimeAndTheTicketTypes() {
        assertEquals(OrderStatus.RESERVED, order.getStatus());
        assertEquals("Filme", order.getMovieTitle());
        assertEquals(Money.of("32"), order.getUnitPrice());
        assertNull(order.getTotal());
        assertEquals(EXPIRES, order.getExpiresAt());
        assertEquals(OrderKey.of("key-1"), order.getOrderKey());
        assertEquals(3, order.getTicketTypes().size());
        assertTrue(order.getItems().isEmpty());
    }

    @Test
    public void ticketTypesSetTheItemsAndTheTotal() {
        order.chooseTickets(2, Arrays.asList(choice("F8", "CRIANCA"), choice("f7", "inteira")), NOW);
        assertEquals(Money.of("48"), order.getTotal());
        assertEquals(SeatCode.of("F7"), order.getItems().get(0).getSeat());
        assertEquals(TicketTypeCode.of("INTEIRA"), order.getItems().get(0).getTicketType());
        assertEquals(Money.of("16"), order.getItems().get(1).getPrice());

        order.chooseTickets(2, Arrays.asList(choice("F7", "MEIA_ESTUDANTE"), choice("F8", "CRIANCA")), NOW);
        assertEquals(Money.of("32"), order.getTotal());
    }

    @Test
    public void ticketRules() {
        assertError(5016, () -> order.chooseTickets(3, Arrays.asList(choice("F7", "INTEIRA"), choice("F8", "INTEIRA")), NOW));
        assertError(5015, () -> order.chooseTickets(2, Arrays.asList(choice("F7", "INTEIRA"), choice("F7", "INTEIRA")), NOW));
        assertError(5015, () -> order.chooseTickets(2, Arrays.asList(choice("F7", "INTEIRA"), choice("A1", "INTEIRA")), NOW));
        assertError(5015, () -> order.chooseTickets(2, Collections.singletonList(choice("F7", "INTEIRA")), NOW));
        assertError(5015, () -> order.chooseTickets(2, Arrays.asList(choice("F7", "INTEIRA"), choice("F8", "MEIA_IDOSO")), NOW));
        assertNull(order.getTotal());
    }

    @Test
    public void confirmNeedsEverySeatTypedAndIsIdempotent() {
        assertError(5014, () -> order.confirm(NOW));
        order.chooseTickets(2, Arrays.asList(choice("F7", "INTEIRA"), choice("F8", "INTEIRA")), NOW);
        assertTrue(order.confirm(NOW.plusMinutes(1)));
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(NOW.plusMinutes(1), order.getConfirmedAt());
        assertFalse(order.confirm(NOW.plusMinutes(2)));
        assertError(5019, () -> order.chooseTickets(2, Arrays.asList(choice("F7", "CRIANCA"), choice("F8", "CRIANCA")), NOW));
    }

    @Test
    public void onlyConfirmedOrdersArePaid() {
        assertError(5010, order::ensurePayable);
        OrderEntity confirmed = confirmed();
        confirmed.ensurePayable();
        try {
            confirmed.markPaid(charge(PartnerCharge.Status.PAID), NOW);
            fail("CONFIRMED -> PAID only through the charge");
        } catch (ApiException expected) {
            /*ok*/
        }
        confirmed.awaitCharge(charge(PartnerCharge.Status.PENDING), NOW);
        confirmed.markPaid(charge(PartnerCharge.Status.PAID), NOW);
        assertEquals(OrderStatus.PAID, confirmed.getStatus());
        assertEquals("TX-1", confirmed.getTransactionId());
        assertEquals(2, confirmed.getTickets().size());
        assertError(5010, confirmed::ensurePayable);
        assertError(5007, () -> confirmed.cancel(NOW));
    }

    @Test
    public void chargeWaitsInPaymentPending() {
        OrderEntity pending = confirmed();
        pending.awaitCharge(charge(PartnerCharge.Status.PENDING), NOW);
        assertEquals(OrderStatus.PAYMENT_PENDING, pending.getStatus());
        assertEquals(CHARGE, pending.getChargeId());
        assertEquals(ChargeMethod.PIX, pending.getChargeMethod());
        assertEquals(EXPIRES, pending.getChargeExpiresAt());
        assertTrue(pending.isCharge(CHARGE));
        assertFalse(pending.isCharge(ChargeId.of("c-9")));
        assertError(5007, () -> pending.cancel(NOW));
        assertError(5010, pending::ensurePayable);
        pending.cancelFor(CancelReason.PAYMENT_REFUSED, NOW);
        assertEquals(OrderStatus.CANCELED, pending.getStatus());
    }

    @Test
    public void customerCancelsBeforePaying() {
        order.cancel(NOW);
        assertEquals(CancelReason.CUSTOMER, order.getCancelReason());
        assertError(5007, () -> order.cancel(NOW));

        OrderEntity confirmed = confirmed();
        confirmed.cancel(NOW);
        assertEquals(OrderStatus.CANCELED, confirmed.getStatus());
    }

    @Test
    public void expirationOnlyForOpenOrders() {
        assertFalse(order.isExpired(EXPIRES.minusSeconds(1)));
        assertTrue(order.isExpired(EXPIRES));
        order.cancelFor(CancelReason.EXPIRED, EXPIRES);
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        assertFalse(order.isExpired(EXPIRES.plusMinutes(1)));
    }

    @Test
    public void lateChargeAndCanceledShowtimeRequestARefund() {
        OrderEntity late = confirmed();
        late.awaitCharge(charge(PartnerCharge.Status.PENDING), NOW);
        late.cancelFor(CancelReason.EXPIRED, NOW);
        late.lateCharge(charge(PartnerCharge.Status.PAID), NOW.plusMinutes(1));
        late.lateCharge(charge(PartnerCharge.Status.PAID), NOW.plusMinutes(2));
        assertEquals(OrderStatus.CANCELED, late.getStatus());
        assertEquals(NOW.plusMinutes(1), late.getLateChargeAt());
        assertEquals("TX-1", late.getTransactionId());
        assertTrue(late.isRefundPending());
        late.refunded(NOW.plusMinutes(3));
        late.refunded(NOW.plusMinutes(4));
        assertEquals(NOW.plusMinutes(3), late.getRefundedAt());
        assertFalse(late.isRefundPending());

        OrderEntity paid = paid(6L);
        paid.refundForCanceledShowtime(NOW);
        assertEquals(OrderStatus.REFUNDED, paid.getStatus());
        assertTrue(paid.isRefundPending());
        paid.requestRefund(NOW.plusMinutes(5));
        assertEquals(NOW, paid.getRefundRequestedAt());

        OrderEntity byThePartner = paid(7L);
        byThePartner.refundedByThePartner(NOW);
        assertEquals(OrderStatus.REFUNDED, byThePartner.getStatus());
        assertNotNull(byThePartner.getRefundedAt());

        assertError(5010, () -> order.refundForCanceledShowtime(NOW));
        try {
            order.refunded(NOW);
            fail();
        } catch (IllegalStateException expected) {
            /*no refund requested*/
        }
        try {
            order.lateCharge(charge(PartnerCharge.Status.PAID), NOW);
            fail();
        } catch (IllegalStateException expected) {
            /*the order is still open*/
        }
    }

    @Test
    public void statusTable() {
        assertTrue(OrderStatus.RESERVED.canChangeTo(OrderStatus.CONFIRMED));
        assertFalse(OrderStatus.RESERVED.canChangeTo(OrderStatus.PAID));
        assertTrue(OrderStatus.CONFIRMED.canChangeTo(OrderStatus.PAYMENT_PENDING));
        assertFalse("spec 026", OrderStatus.CONFIRMED.canChangeTo(OrderStatus.PAID));
        assertTrue(OrderStatus.PAYMENT_PENDING.canChangeTo(OrderStatus.CANCELED));
        assertFalse(OrderStatus.PAYMENT_PENDING.customerCanCancel());
        assertTrue(OrderStatus.PAID.canChangeTo(OrderStatus.REFUNDED));
        assertFalse(OrderStatus.PAID.canChangeTo(OrderStatus.CANCELED));
        assertFalse(OrderStatus.CANCELED.canChangeTo(OrderStatus.RESERVED));
        assertFalse(OrderStatus.REFUNDED.canChangeTo(OrderStatus.PAID));
    }

    @Test
    public void invoiceAndTicketsOnlyForPaidOrders() {
        assertFalse(order.attachInvoice(InvoiceNumber.of("NFP-ABCDEF12"), NOW));
        assertNull(order.getInvoiceNumber());
        OrderEntity paid = pending(8L);
        paid.markPaid(new PartnerCharge(CHARGE, PartnerCharge.Status.PAID, ChargeMethod.PIX, null, null, null, "TX-1",
                NOW, null), NOW);
        assertTrue(paid.attachInvoice(InvoiceNumber.of("NFP-ABCDEF12"), NOW));
        assertFalse("the first invoice stays", paid.attachInvoice(InvoiceNumber.of("NFP-OTHER001"), NOW));
        assertEquals(InvoiceNumber.of("NFP-ABCDEF12"), paid.getInvoiceNumber());
        try {
            order.markTicketsSent(NOW);
            fail();
        } catch (IllegalStateException expected) {
            /*ok*/
        }
    }

    @Test
    public void ticketCodeFormat() {
        assertTrue(TicketCode.random().value().matches("TKT-[A-Z0-9]{10}"));
        try {
            TicketCode.of("TKT-123");
            fail();
        } catch (IllegalArgumentException expected) {
            /*too short*/
        }
    }

    static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }

    /*spec 033*/
    @Test
    public void paidOrderCanceledByTheCustomer() {
        OrderEntity order = com.huntercodexs.cinegate.order.OrderFixtures.paid(3);
        LocalDateTime now = com.huntercodexs.cinegate.order.OrderFixtures.NOW;
        assertEquals(now, order.getPaidConfirmedAt());
        assertEquals(now, order.cancelWindowStart());
        try {
            order.cancelPaidByCustomer(CustomerCancelReason.OTHER, "  ", now);
            fail();
        } catch (IllegalArgumentException expected) {
            assertEquals(OrderStatus.PAID, order.getStatus());
        }
        order.cancelPaidByCustomer(CustomerCancelReason.WRONG_SHOWTIME, "", now.plusMinutes(1));
        assertEquals(OrderStatus.REFUNDED, order.getStatus());
        assertEquals(CancelReason.CUSTOMER, order.getCancelReason());
        assertEquals(CustomerCancelReason.WRONG_SHOWTIME, order.getCustomerCancelReason());
        assertNull(order.getCustomerCancelComment());
        assertTrue(order.isRefundPending());
    }

    @Test
    public void onlyAPaidOrderIsCanceledWithAReason() {
        OrderEntity order = com.huntercodexs.cinegate.order.OrderFixtures.pending(3);
        try {
            order.cancelPaidByCustomer(CustomerCancelReason.CHANGE_OF_PLANS, null,
                    com.huntercodexs.cinegate.order.OrderFixtures.NOW);
            fail();
        } catch (com.huntercodexs.cinegate.order.config.error.ApiException e) {
            assertEquals(5007, e.getErrorCode());
        }
    }

    @Test
    public void ordersPaidBeforeSpec033CountTheWindowFromThePartnerPayment() {
        OrderEntity order = com.huntercodexs.cinegate.order.OrderFixtures.paid(3);
        org.springframework.test.util.ReflectionTestUtils.setField(order, "paidConfirmedAt", null);
        assertEquals(order.getPaidAt(), order.cancelWindowStart());
    }
}
