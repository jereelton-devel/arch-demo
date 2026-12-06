package com.huntercodexs.cinegate.order;

import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.service.OrderSettlement;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;

/**
 * Orders in each state of the checkout, for the tests of the callbacks and the reconciliation.
 */
public final class OrderFixtures {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    public static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);
    public static final LocalDateTime EXPIRES = NOW.plusMinutes(10);
    public static final PartnerId PARTNER = PartnerId.of(uuid(1));
    public static final ShowtimeId SHOWTIME = ShowtimeId.of("1");
    public static final SeatSelection SEATS = SeatSelection.of(Arrays.asList("F7", "F8"));
    public static final ReservationCode CODE = ReservationCode.of("abc");
    public static final ChargeId CHARGE = ChargeId.of("c-1");
    public static final InvoiceNumber PARTNER_INVOICE = InvoiceNumber.of("NFP-ABCDEF12");

    private OrderFixtures() {
    }

    public static Showtime showtime() {
        return new Showtime(SHOWTIME, "Filme", LocalDateTime.of(2026, 12, 4, 19, 0), Money.of("32"),
                Arrays.asList(new TicketType(TicketTypeCode.of("INTEIRA"), "Inteira", Money.of("32")),
                        new TicketType(TicketTypeCode.of("MEIA_ESTUDANTE"), "Meia-entrada estudante", Money.of("16"))),
                new HashSet<>(SEATS.seats()));
    }

    public static OrderEntity reserved(long id) {
        OrderEntity order = OrderEntity.reserve(UserId.of(uuid(7)), PARTNER, showtime(), new Reservation(CODE, SEATS, EXPIRES),
                OrderKey.of("key-" + id), NOW);
        ReflectionTestUtils.setField(order, "id", id);
        /*spec 025: the public id of a fixture order is derived from its internal id (uuid(3) for order 3)*/
        ReflectionTestUtils.setField(order, "publicId", uuid(id));
        return order;
    }

    public static OrderEntity confirmed(long id) {
        OrderEntity order = reserved(id);
        order.chooseTickets(2, Arrays.asList(new ItemChoice(SeatCode.of("F7"), TicketTypeCode.of("INTEIRA")),
                new ItemChoice(SeatCode.of("F8"), TicketTypeCode.of("MEIA_ESTUDANTE"))), NOW);
        order.confirm(NOW);
        return order;
    }

    /*charge of the partner (spec 026) in a given status: PAID carries the proof of payment and the invoice*/
    public static PartnerCharge charge(PartnerCharge.Status status) {
        boolean paid = status == PartnerCharge.Status.PAID || status == PartnerCharge.Status.REFUNDED;
        return new PartnerCharge(CHARGE, status, ChargeMethod.PIX, null, "PIX-PARTNER-SIM|c-1|48.00", EXPIRES,
                paid ? "TX-1" : null, paid ? NOW.plusMinutes(1) : null, paid ? PARTNER_INVOICE : null);
    }

    /*charge asked to the partner: waiting for the customer to pay in the partner environment*/
    public static OrderEntity pending(long id) {
        OrderEntity order = confirmed(id);
        order.awaitCharge(charge(PartnerCharge.Status.PENDING), NOW);
        return order;
    }

    public static OrderEntity paid(long id) {
        OrderEntity order = pending(id);
        order.markPaid(charge(PartnerCharge.Status.PAID), NOW);
        order.attachInvoice(PARTNER_INVOICE, NOW);
        order.markTicketsSent(NOW);
        return order;
    }

    public static OrderSettlement settlement(OrderRepository repository, PartnerIntegrationClient partnerClient,
                                             MailerClient mailerClient, LocalDateTime now) {
        OrderSettlement settlement = new OrderSettlement();
        ReflectionTestUtils.setField(settlement, "repository", repository);
        ReflectionTestUtils.setField(settlement, "partnerClient", partnerClient);
        ReflectionTestUtils.setField(settlement, "mailerClient", mailerClient);
        ReflectionTestUtils.setField(settlement, "usersClient", mock(UsersClient.class));
        at(settlement, now);
        return settlement;
    }

    public static void at(OrderSettlement settlement, LocalDateTime now) {
        ReflectionTestUtils.setField(settlement, "clock", Clock.fixed(now.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }

    public static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
