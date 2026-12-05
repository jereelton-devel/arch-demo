package com.huntercodexs.cinegate.partnersimulator.database.model;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.domain.*;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.Arrays;

import static org.junit.Assert.*;

public class ReservationEntityTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 10, 0);
    private static final LocalDateTime EXPIRES = NOW.plusMinutes(10);

    private ShowtimeEntity showtime;

    @Before
    public void setUp() {
        showtime = ShowtimeEntity.create("Filme", "Sala 1", NOW.plusDays(1), Money.of("30"), RoomLayout.of(2, 2));
    }

    private SeatStatus status(String code) {
        return showtime.getSeats().stream().filter(s -> s.getCode().value().equals(code)).findFirst().get().getStatus();
    }

    private static SeatSelection seats(String... codes) {
        return SeatSelection.of(Arrays.asList(codes));
    }

    private ReservationEntity reserve(String... codes) {
        return ReservationEntity.reserve(showtime, seats(codes), NOW, EXPIRES, null);
    }

    @Test
    public void reserveThenConfirmSellsTheSeats() {
        ReservationEntity reservation = reserve("A1", "B2");
        assertEquals(ReservationStatus.RESERVED, reservation.getStatus());
        assertEquals(EXPIRES, reservation.getExpiresAt());
        assertEquals(SeatStatus.RESERVED, status("A1"));

        reservation.confirm(NOW.plusMinutes(5));

        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertEquals(SeatStatus.SOLD, status("A1"));
        assertEquals(SeatStatus.SOLD, status("B2"));
        assertEquals(SeatStatus.AVAILABLE, status("A2"));
    }

    @Test
    public void releaseMakesTheSeatsAvailableAgain() {
        ReservationEntity reservation = reserve("A1");
        reservation.release(NOW);
        assertEquals(ReservationStatus.RELEASED, reservation.getStatus());
        assertEquals(SeatStatus.AVAILABLE, status("A1"));
    }

    @Test
    public void confirmAndReleaseAreIdempotent() {
        ReservationEntity confirmed = reserve("A1");
        confirmed.confirm(NOW);
        confirmed.confirm(NOW);
        assertEquals(ReservationStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(SeatStatus.SOLD, status("A1"));

        ReservationEntity released = reserve("A2");
        released.release(NOW);
        released.release(NOW);
        assertEquals(ReservationStatus.RELEASED, released.getStatus());
        assertEquals(SeatStatus.AVAILABLE, status("A2"));
    }

    @Test
    public void confirmedReservationCannotBeReleased() {
        ReservationEntity reservation = reserve("A1");
        reservation.confirm(NOW);
        assertError(9006, () -> reservation.release(NOW));
        assertEquals(SeatStatus.SOLD, status("A1"));
    }

    @Test
    public void reservedSeatCannotBeReservedAgain() {
        reserve("A1");
        assertError(9003, () -> reserve("A2", "A1"));
    }

    @Test
    public void unknownSeatIsRejected() {
        assertError(9002, () -> reserve("Z9"));
    }

    @Test
    public void releasedReservationCannotBeConfirmed() {
        ReservationEntity reservation = reserve("A1");
        reservation.release(NOW);
        assertError(9006, () -> reservation.confirm(NOW));
        assertEquals(SeatStatus.AVAILABLE, status("A1"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void expiresAtMustBeInTheFuture() {
        ReservationEntity.reserve(showtime, seats("A1"), NOW, NOW, null);
    }

    @Test
    public void expiresOnlyWhenDue() {
        ReservationEntity reservation = reserve("A1");
        assertFalse(reservation.expire(EXPIRES.minusSeconds(1)));
        assertEquals(ReservationStatus.RESERVED, reservation.getStatus());

        assertTrue(reservation.expire(EXPIRES));
        assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());
        assertEquals(SeatStatus.AVAILABLE, status("A1"));
        assertFalse(reservation.expire(EXPIRES.plusMinutes(1)));
    }

    @Test
    public void dueOrExpiredReservationCannotBeConfirmed() {
        ReservationEntity due = reserve("A1");
        assertError(9007, () -> due.confirm(EXPIRES));
        assertEquals(SeatStatus.RESERVED, status("A1"));

        due.expire(EXPIRES);
        assertError(9007, () -> due.confirm(EXPIRES));
        assertEquals(SeatStatus.AVAILABLE, status("A1"));
    }

    @Test
    public void releasingExpiredReservationChangesNothing() {
        ReservationEntity reservation = reserve("A1");
        reservation.expire(EXPIRES);
        reservation.release(EXPIRES);
        assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());
    }

    @Test
    public void sameRequestComparesShowtimeAndSeats() {
        ReservationEntity reservation = reserve("A1", "A2");
        assertFalse(reservation.sameRequest(1L, seats("A1", "A2")));
    }

    @Test
    public void canceledShowtimeRejectsReservationsAndBoxOfficeSales() {
        showtime.cancel();
        assertEquals(ShowtimeStatus.CANCELED, showtime.getStatus());
        assertError(9009, () -> reserve("A1"));
        assertError(9009, () -> showtime.sellAtBoxOffice(seats("A1")));
    }

    @Test
    public void boxOfficeSellsOnlyAvailableSeats() {
        showtime.sellAtBoxOffice(seats("A1"));
        assertEquals(SeatStatus.SOLD, status("A1"));

        reserve("A2");
        assertError(9003, () -> showtime.sellAtBoxOffice(seats("A2")));
        assertError(9003, () -> showtime.sellAtBoxOffice(seats("A1")));
    }

    @Test
    public void newShowtimeHasDefaultTicketTypesAndAccessibleSeats() {
        assertEquals(Arrays.asList("INTEIRA", "MEIA_ESTUDANTE", "MEIA_IDOSO", "CRIANCA", "PCD"),
                showtime.getTicketTypes().stream().map(t -> t.getCode().value()).collect(java.util.stream.Collectors.toList()));
        assertEquals("30.00", showtime.getTicketTypes().get(0).getPrice().amount().toPlainString());
        assertEquals("15.00", showtime.getTicketTypes().get(1).getPrice().amount().toPlainString());
        assertFalse(showtime.ensureTicketTypes());

        assertEquals(SeatKind.STANDARD, showtime.getSeats().get(0).getKind());
        assertEquals(SeatKind.WHEELCHAIR, showtime.getSeats().get(2).getKind());
        assertEquals(SeatKind.COMPANION, showtime.getSeats().get(3).getKind());
    }

    private static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
