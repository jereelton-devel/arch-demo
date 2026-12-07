package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantTesting;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.cinegate.partnersimulator.demo.DemoSettings;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationCode;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationRequestDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ShowtimeDetailDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Spec 036: one cinema of the simulator never sees nor changes the showtimes, reservations or charges of another. */
public class TenantIsolationTest {

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    private ShowtimeService showtimes;
    private ReservationService reservations;
    private ShowtimeEntity demoShowtime;
    private ShowtimeEntity centroShowtime;
    private ReservationEntity centroReservation;
    private ChargeEntity centroCharge;

    @Before
    public void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        ShowtimeRepository showtimeRepository = mock(ShowtimeRepository.class);
        ReservationRepository reservationRepository = mock(ReservationRepository.class);
        ChargeRepository chargeRepository = mock(ChargeRepository.class);
        PartnerEvents events = mock(PartnerEvents.class);

        showtimes = new ShowtimeService();
        showtimes.repository = showtimeRepository;
        showtimes.reservationRepository = reservationRepository;
        showtimes.events = events;
        showtimes.clock = clock;
        showtimes.tenants = TenantTesting.tenants();

        reservations = new ReservationService();
        reservations.showtimeRepository = showtimeRepository;
        reservations.reservationRepository = reservationRepository;
        reservations.events = events;
        reservations.clock = clock;
        reservations.settings = new DemoSettings(10);
        reservations.charges = new ChargeService();
        reservations.charges.reservationRepository = reservationRepository;
        reservations.charges.chargeRepository = chargeRepository;
        reservations.charges.events = events;
        reservations.charges.clock = clock;

        LocalDateTime tomorrow = LocalDateTime.of(2026, 12, 4, 20, 0);
        demoShowtime = ShowtimeEntity.create("Filme", "Sala 1", tomorrow, Money.of("30"), RoomLayout.of(1, 2))
                .belongsTo("CINE-DEMO");
        ReflectionTestUtils.setField(demoShowtime, "id", 1L);
        centroShowtime = ShowtimeEntity.create("Filme", "Sala 1", tomorrow, Money.of("30"), RoomLayout.of(1, 2))
                .belongsTo("CINE-CENTRO");
        ReflectionTestUtils.setField(centroShowtime, "id", 2L);
        when(showtimeRepository.findById(1L)).thenReturn(Optional.of(demoShowtime));
        when(showtimeRepository.findById(2L)).thenReturn(Optional.of(centroShowtime));
        when(showtimeRepository.findByTenantOrderByStartsAtAsc("CINE-CENTRO"))
                .thenReturn(Collections.singletonList(centroShowtime));
        when(showtimeRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        LocalDateTime now = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);
        centroReservation = ReservationEntity.reserve(centroShowtime, SeatSelection.of(Collections.singletonList("A1")),
                now, now.plusMinutes(10), null);
        when(reservationRepository.findByCode(any(ReservationCode.class))).thenReturn(Optional.of(centroReservation));
        centroCharge = ChargeEntity.request(centroReservation, ChargeMethod.PIX, Money.of("30"), now.plusMinutes(10), now);
        when(chargeRepository.findByChargeId(centroCharge.getChargeId())).thenReturn(Optional.of(centroCharge));
        when(chargeRepository.findByReservation(centroReservation)).thenReturn(Optional.of(centroCharge));
    }

    private static void assertError(int code, Runnable action) {
        try {
            action.run();
            fail("expected " + code);
        } catch (ApiException e) {
            assertEquals(code, e.getErrorCode());
        }
    }

    @Test
    public void eachCinemaListsAndReadsOnlyItsShowtimes() {
        TenantTesting.as(TenantTesting.CENTRO, () -> {
            assertEquals(1, showtimes.list().size());
            assertEquals(Long.valueOf(2), showtimes.get(2L).getId());
            assertError(9001, () -> showtimes.get(1L));
        });
        TenantTesting.as(TenantTesting.DEMO, () -> assertError(9001, () -> showtimes.get(2L)));
    }

    @Test
    public void aCinemaCannotReserveNorTouchTheReservationsOfAnother() {
        ReservationRequestDto request = new ReservationRequestDto();
        request.setShowtimeId(2L);
        request.setSeats(Arrays.asList("A2"));
        TenantTesting.as(TenantTesting.DEMO, () -> {
            assertError(9001, () -> reservations.reserve(request, null));
            assertError(9004, () -> reservations.confirm(centroReservation.getCode().value()));
            assertError(9004, () -> reservations.releaseAtBoxOffice(centroReservation.getCode().value()));
            assertError(9013, () -> reservations.charges.pay(centroCharge.getChargeId(), true, true, false));
        });
        TenantTesting.as(TenantTesting.CENTRO, () ->
                assertEquals("PAID", reservations.charges.pay(centroCharge.getChargeId(), true, true, false).getStatus()));
    }

    @Test
    public void aShowtimeIsCreatedInTheCinemaOfTheRequestWithItsMedia() {
        TenantTesting.as(TenantTesting.CENTRO, () -> {
            ShowtimeDetailDto created = showtimes.create("Novo", "Sala 3", LocalDateTime.of(2026, 12, 5, 20, 0), 90,
                    Money.of("20"), RoomLayout.of(1, 1), "https://cdn.example.com/p.png", " ", null);
            assertEquals("https://cdn.example.com/p.png", created.getPosterUrl());
            assertNull(created.getBannerUrl());
        });
        ShowtimeDetailDto mainCinema = showtimes.create("Job", "Sala 1", LocalDateTime.of(2026, 12, 5, 20, 0), 90,
                Money.of("20"), RoomLayout.of(1, 1));
        assertNull(mainCinema.getPosterUrl());
    }

    @Test
    public void theMediaIsChangedAndAnInvalidUrlIsRejected() {
        TenantTesting.as(TenantTesting.DEMO, () -> {
            ShowtimeDetailDto changed = showtimes.updateMedia(1L, null, "http://localhost:4300/media/banners/f.mp4");
            assertEquals("http://localhost:4300/media/banners/f.mp4", changed.getBannerUrl());
            assertError(9022, () -> showtimes.updateMedia(1L, "javascript:alert(1)", null));
            assertError(9001, () -> showtimes.updateMedia(2L, null, null));
        });
        assertEquals("CINE-DEMO", demoShowtime.getTenant());
    }
}
