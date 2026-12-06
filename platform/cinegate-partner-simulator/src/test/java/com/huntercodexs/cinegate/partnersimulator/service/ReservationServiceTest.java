package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.cinegate.partnersimulator.demo.DemoSettings;
import com.huntercodexs.cinegate.partnersimulator.domain.*;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationRequestDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class ReservationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    private ReservationService service;
    private ShowtimeEntity showtime;

    @Before
    public void setUp() {
        service = new ReservationService();
        service.showtimeRepository = mock(ShowtimeRepository.class);
        service.reservationRepository = mock(ReservationRepository.class);
        service.events = mock(PartnerEvents.class);
        service.clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service.settings = new DemoSettings(10);
        service.charges = new ChargeService();
        service.charges.chargeRepository = mock(ChargeRepository.class);
        service.charges.events = service.events;
        service.charges.clock = service.clock;
        when(service.charges.chargeRepository.findByReservation(any())).thenReturn(Optional.empty());

        showtime = ShowtimeEntity.create("Filme", "Sala 1", LocalDateTime.of(2026, 12, 4, 19, 0), Money.of("30"),
                RoomLayout.of(2, 2));
        ReflectionTestUtils.setField(showtime, "id", 1L);
        when(service.showtimeRepository.findById(1L)).thenReturn(Optional.of(showtime));
        when(service.reservationRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static ReservationRequestDto request(Long showtimeId, String... seats) {
        ReservationRequestDto request = new ReservationRequestDto();
        request.setShowtimeId(showtimeId);
        request.setSeats(Arrays.asList(seats));
        return request;
    }

    private ReservationEntity existing(String... seats) {
        return ReservationEntity.reserve(showtime, SeatSelection.of(Arrays.asList(seats)),
                LocalDateTime.ofInstant(NOW, ZoneOffset.UTC), LocalDateTime.ofInstant(NOW, ZoneOffset.UTC).plusMinutes(10), "key-1");
    }

    @Test
    public void reserveHoldsTheSeatsForTheConfiguredTime() {
        ReservationDto dto = service.reserve(request(1L, "A1", "A2"), "key-1");

        assertEquals("RESERVED", dto.getStatus());
        assertEquals(LocalDateTime.of(2026, 12, 3, 12, 10), dto.getExpiresAt());
        ArgumentCaptor<ReservationEntity> saved = ArgumentCaptor.forClass(ReservationEntity.class);
        verify(service.reservationRepository).save(saved.capture());
        assertEquals("key-1", saved.getValue().getIdempotencyKey());
        verifyZeroInteractions(service.events);
    }

    @Test
    public void reserveUsesTheHoldTimeOfTheDemoSettings() {
        service.settings.holdSeconds(3L);
        ReservationDto dto = service.reserve(request(1L, "A1"), null);
        assertEquals(LocalDateTime.of(2026, 12, 3, 12, 0, 3), dto.getExpiresAt());
    }

    @Test
    public void repeatedIdempotencyKeyReturnsTheSameReservation() {
        ReservationEntity reservation = existing("A1", "A2");
        when(service.reservationRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(reservation));

        ReservationDto dto = service.reserve(request(1L, "A2", "A1".toLowerCase()), "key-1");

        assertEquals(reservation.getCode().value(), dto.getCode());
        verify(service.reservationRepository, never()).save(any());
    }

    @Test
    public void idempotencyKeyOfAnotherRequestIsRejected() {
        when(service.reservationRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing("A1")));
        assertError(9008, () -> service.reserve(request(1L, "B1"), "key-1"));
        verify(service.reservationRepository, never()).save(any());
    }

    @Test
    public void unknownShowtime() {
        assertError(9001, () -> service.reserve(request(9L, "A1"), null));
    }

    @Test
    public void expireReleasesAndNotifiesOnlyWhenDue() {
        ReservationEntity reservation = existing("A1");
        when(service.reservationRepository.findByCode(reservation.getCode())).thenReturn(Optional.of(reservation));

        assertFalse(service.expire(reservation.getCode().value()));
        verifyZeroInteractions(service.events);

        service.clock = Clock.fixed(NOW.plusSeconds(600), ZoneOffset.UTC);
        assertTrue(service.expire(reservation.getCode().value()));
        assertEquals(ReservationStatus.EXPIRED, reservation.getStatus());

        ArgumentCaptor<PartnerEvent> event = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(service.events).publishAfterCommit(event.capture());
        assertEquals(PartnerEventType.RESERVATION_EXPIRED, event.getValue().getType());
        assertEquals("1", event.getValue().getShowtimeId());
        assertEquals(reservation.getCode().value(), event.getValue().getReservationCode());
        assertEquals(Collections.singletonList("A1"), event.getValue().getSeats());
        assertEquals("2026-12-03T12:10:00Z", event.getValue().getOccurredAt());
    }

    @Test
    public void releaseByThePlatformDoesNotNotifyButBoxOfficeReleaseDoesOnce() {
        ReservationEntity platform = existing("A1");
        when(service.reservationRepository.findByCode(platform.getCode())).thenReturn(Optional.of(platform));
        service.release(platform.getCode().value());
        verifyZeroInteractions(service.events);

        ReservationEntity boxOffice = existing("A2");
        when(service.reservationRepository.findByCode(boxOffice.getCode())).thenReturn(Optional.of(boxOffice));
        service.releaseAtBoxOffice(boxOffice.getCode().value());
        service.releaseAtBoxOffice(boxOffice.getCode().value());
        verify(service.events, times(1)).publishAfterCommit(any());
    }

    @Test
    public void unknownReservation() {
        when(service.reservationRepository.findByCode(any())).thenReturn(Optional.empty());
        assertError(9004, () -> service.confirm("nope"));
    }

    static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
