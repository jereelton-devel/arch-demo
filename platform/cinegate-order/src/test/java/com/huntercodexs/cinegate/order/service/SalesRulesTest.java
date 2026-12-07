package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.OrderFixtures;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.domain.*;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;

import static com.huntercodexs.cinegate.order.OrderFixtures.NOW;
import static com.huntercodexs.cinegate.order.OrderFixtures.assertError;
import static org.junit.Assert.*;

public class SalesRulesTest {

    private final SalesRules rules = new SalesRules();

    private static Showtime showtime(LocalDateTime startsAt, LocalDateTime endsAt, int total, int available) {
        return new Showtime(ShowtimeId.of("1"), "Filme", startsAt, endsAt, total, available, Money.of("32"),
                Collections.emptyList(), Collections.emptySet());
    }

    @Test
    public void salesCloseFortyMinutesBeforeTheEndOrAtTheStartWithoutEnd() {
        assertEquals(NOW.plusMinutes(80), rules.salesCloseAt(NOW, NOW.plusMinutes(120)));
        assertEquals(NOW, rules.salesCloseAt(NOW, null));
        assertFalse(rules.checkReservation(showtime(NOW.plusMinutes(1), NOW.plusMinutes(121), 10, 1), false, NOW));
        assertError(5025, () -> rules.checkReservation(showtime(NOW.minusMinutes(80), NOW.plusMinutes(40), 10, 10),
                true, NOW));
        assertTrue(rules.checkReservation(showtime(NOW.minusMinutes(80), NOW.plusMinutes(41), 10, 10), true, NOW));
        assertError(5025, () -> rules.checkReservation(showtime(NOW, null, 10, 10), true, NOW));
    }

    @Test
    public void lateSaleNeedsAcceptanceAndSixtyPercentFree() {
        Showtime started = showtime(NOW, NOW.plusMinutes(120), 100, 60);
        assertError(5026, () -> rules.checkReservation(started, false, NOW));
        assertTrue(rules.checkReservation(started, true, NOW));
        assertError(5027, () -> rules.checkReservation(showtime(NOW, NOW.plusMinutes(120), 100, 59), true, NOW));
        /*room unknown (no seats told): not free enough*/
        assertError(5027, () -> rules.checkReservation(showtime(NOW, NOW.plusMinutes(120), 0, 0), true, NOW));
        rules.minFreeRatio = 0.5;
        assertTrue(rules.checkReservation(showtime(NOW, NOW.plusMinutes(120), 100, 50), true, NOW));
    }

    @Test
    public void chargeEndsAtTheReservationEndOrThirtyMinutesBeforeTheShowtimeEnd() {
        OrderEntity order = OrderFixtures.confirmed(3);
        assertEquals(OrderFixtures.EXPIRES, rules.chargeDeadline(order));
        ReflectionTestUtils.setField(order, "endsAt", NOW.plusMinutes(100));
        assertEquals(OrderFixtures.EXPIRES, rules.chargeDeadline(order));
        ReflectionTestUtils.setField(order, "endsAt", NOW.plusMinutes(35));
        assertEquals(NOW.plusMinutes(5), rules.chargeDeadline(order));
        assertError(5025, () -> rules.checkPayment(order, true, NOW.plusMinutes(5)));
    }

    @Test
    public void paymentAfterTheStartRecordsTheAcceptance() {
        OrderEntity order = OrderFixtures.confirmed(3);
        ReflectionTestUtils.setField(order, "startsAt", NOW.plusMinutes(2));
        rules.checkPayment(order, false, NOW);
        assertNull(order.getLateEntryAcceptedAt());
        assertError(5026, () -> rules.checkPayment(order, false, NOW.plusMinutes(3)));
        rules.checkPayment(order, true, NOW.plusMinutes(3));
        assertEquals(NOW.plusMinutes(3), order.getLateEntryAcceptedAt());
        /*accepted once: no need to accept again*/
        rules.checkPayment(order, false, NOW.plusMinutes(4));
    }

    @Test
    public void customerCancelWindowIsFifteenMinutesAfterThePaidConfirmation() {
        OrderEntity order = OrderFixtures.paid(3);
        rules.checkCustomerCancel(order, NOW.plusMinutes(14).plusSeconds(59));
        assertError(5028, () -> rules.checkCustomerCancel(order, NOW.plusMinutes(15)));
        assertError(5028, () -> rules.checkCustomerCancel(OrderFixtures.confirmed(4), NOW));
    }
}
