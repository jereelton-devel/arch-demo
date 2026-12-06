package com.huntercodexs.cinegate.order.database.model;

import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.domain.*;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.junit.Assert.*;

public class OrderEntityTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);
    private static final LocalDateTime EXPIRES = NOW.plusMinutes(10);
    private static final SeatSelection SEATS = SeatSelection.of(Arrays.asList("F7", "F8"));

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
        confirmed.markPaid(PaymentId.of(uuid(3)), NOW);
        assertEquals(OrderStatus.PAID, confirmed.getStatus());
        assertEquals(2, confirmed.getTickets().size());
        assertError(5010, confirmed::ensurePayable);
        assertError(5007, () -> confirmed.cancel(NOW));
    }

    @Test
    public void pixWaitsInPaymentPending() {
        OrderEntity pending = confirmed();
        pending.awaitPixPayment(PaymentId.of(uuid(4)), "qr", EXPIRES, NOW);
        assertEquals(OrderStatus.PAYMENT_PENDING, pending.getStatus());
        assertEquals("qr", pending.getPixQrCode());
        assertError(5007, () -> pending.cancel(NOW));
        assertError(5010, pending::ensurePayable);
        pending.markPaid(PaymentId.of(uuid(4)), NOW);
        assertEquals(OrderStatus.PAID, pending.getStatus());
    }

    @Test
    public void refusedPaymentCancelsTheOrder() {
        OrderEntity refused = confirmed();
        refused.refusePayment(PaymentId.of(uuid(5)), NOW);
        assertEquals(OrderStatus.CANCELED, refused.getStatus());
        assertEquals(CancelReason.PAYMENT_REFUSED, refused.getCancelReason());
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
    public void lostReservationAndCanceledShowtimeRequestARefund() {
        OrderEntity lost = confirmed();
        lost.loseReservation(PaymentId.of(uuid(5)), NOW);
        assertEquals(CancelReason.RESERVATION_LOST, lost.getCancelReason());
        assertEquals(PaymentId.of(uuid(5)), lost.getPaymentId());
        assertTrue(lost.isRefundPending());
        lost.refunded(NOW.plusMinutes(1));
        lost.refunded(NOW.plusMinutes(2));
        assertEquals(NOW.plusMinutes(1), lost.getRefundedAt());
        assertFalse(lost.isRefundPending());

        OrderEntity paid = confirmed();
        paid.markPaid(PaymentId.of(uuid(6)), NOW);
        paid.refundForCanceledShowtime(NOW);
        assertEquals(OrderStatus.REFUNDED, paid.getStatus());
        assertTrue(paid.isRefundPending());
        paid.requestRefund(PaymentId.of(uuid(6)), NOW.plusMinutes(5));
        assertEquals(NOW, paid.getRefundRequestedAt());

        assertError(5010, () -> order.refundForCanceledShowtime(NOW));
        try {
            order.refunded(NOW);
            fail();
        } catch (IllegalStateException expected) {
            /*no refund requested*/
        }
    }

    @Test
    public void statusTable() {
        assertTrue(OrderStatus.RESERVED.canChangeTo(OrderStatus.CONFIRMED));
        assertFalse(OrderStatus.RESERVED.canChangeTo(OrderStatus.PAID));
        assertTrue(OrderStatus.CONFIRMED.canChangeTo(OrderStatus.PAYMENT_PENDING));
        assertTrue(OrderStatus.PAYMENT_PENDING.canChangeTo(OrderStatus.CANCELED));
        assertFalse(OrderStatus.PAYMENT_PENDING.customerCanCancel());
        assertTrue(OrderStatus.PAID.canChangeTo(OrderStatus.REFUNDED));
        assertFalse(OrderStatus.PAID.canChangeTo(OrderStatus.CANCELED));
        assertFalse(OrderStatus.CANCELED.canChangeTo(OrderStatus.RESERVED));
        assertFalse(OrderStatus.REFUNDED.canChangeTo(OrderStatus.PAID));
    }

    @Test
    public void invoiceAndTicketsOnlyForPaidOrders() {
        try {
            order.attachInvoice(InvoiceNumber.of("SIM-2026-ABCDEF12"), NOW);
            fail();
        } catch (IllegalStateException expected) {
            /*ok*/
        }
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

    /*spec 016: "CPF na nota" changes only until the payment*/
    @Test
    public void documentOnInvoiceUntilThePayment() {
        assertFalse(order.isDocumentOnInvoice());
        assertTrue(order.chooseDocumentOnInvoice(true, NOW));
        assertFalse(order.chooseDocumentOnInvoice(true, NOW));
        OrderEntity confirmed = com.huntercodexs.cinegate.order.OrderFixtures.confirmed(4L);
        assertTrue(confirmed.chooseDocumentOnInvoice(true, NOW));
        assertTrue(confirmed.chooseDocumentOnInvoice(false, NOW));
        OrderEntity paid = com.huntercodexs.cinegate.order.OrderFixtures.paid(5L);
        try {
            paid.chooseDocumentOnInvoice(true, NOW);
            fail();
        } catch (com.huntercodexs.cinegate.order.config.error.ApiException e) {
            assertEquals(5019, e.getErrorCode());
        }
        assertFalse(paid.isDocumentOnInvoice());
    }
}
