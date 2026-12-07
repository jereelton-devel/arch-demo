package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantTesting;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.*;
import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ShowtimeDetailDto;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class ShowtimeServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);

    private ShowtimeService service;
    private ShowtimeEntity showtime;

    @Before
    public void setUp() {
        service = new ShowtimeService();
        service.repository = mock(ShowtimeRepository.class);
        service.reservationRepository = mock(ReservationRepository.class);
        service.events = mock(PartnerEvents.class);
        service.clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service.tenants = TenantTesting.tenants();

        showtime = ShowtimeEntity.create("Filme", "Sala 1", LOCAL_NOW.plusDays(1), Money.of("30"), RoomLayout.of(2, 2));
        ReflectionTestUtils.setField(showtime, "id", 1L);
        when(service.repository.findById(1L)).thenReturn(Optional.of(showtime));
    }

    @Test
    public void movieSheetIsKeptChangedAndRemovedBySpec036() {
        assertNull(service.get(1L).getMovie());

        MovieDetailsDto sheet = new MovieDetailsDto();
        sheet.setSynopsis(" Uma IA encontra a última linha. ");
        sheet.setAgeRating("14");
        sheet.setContentDescriptors(Arrays.asList("Violência", "Drogas lícitas"));
        sheet.setCast(Arrays.asList("Rafael Monteiro", "Lúcia Andrade"));
        sheet.setReleaseYear(2026);
        ShowtimeDetailDto dto = service.updateMovie(1L, sheet);

        assertEquals("Uma IA encontra a última linha.", dto.getMovie().getSynopsis());
        assertEquals("14", dto.getMovie().getAgeRating());
        assertEquals(Arrays.asList("Violência", "Drogas lícitas"), dto.getMovie().getContentDescriptors());
        assertEquals(Arrays.asList("Rafael Monteiro", "Lúcia Andrade"), dto.getMovie().getCast());
        assertNull(dto.getMovie().getGenres());
        /*the list survives the column (one item per line)*/
        assertEquals("Rafael Monteiro\nLúcia Andrade", ReflectionTestUtils.getField(showtime, "movieCast"));

        MovieDetailsDto invalid = new MovieDetailsDto();
        invalid.setAgeRating("15");
        ReservationServiceTest.assertError(9023, () -> service.updateMovie(1L, invalid));
        assertEquals("14", service.get(1L).getMovie().getAgeRating());

        assertNull(service.updateMovie(1L, new MovieDetailsDto()).getMovie());
    }

    @Test
    public void detailShowsTicketTypesAndSeatKinds() {
        ShowtimeDetailDto dto = service.get(1L);
        assertEquals(5, dto.getTicketTypes().size());
        assertEquals("MEIA_ESTUDANTE", dto.getTicketTypes().get(1).getCode());
        assertEquals("15.00", dto.getTicketTypes().get(1).getPrice().toPlainString());
        assertEquals("WHEELCHAIR", dto.getSeats().get(2).getKind());
        assertEquals("SCHEDULED", dto.getStatus());
    }

    @Test
    public void boxOfficeSaleSellsAndNotifiesSeatsChanged() {
        ShowtimeDetailDto dto = service.sellAtBoxOffice(1L, Arrays.asList("A1", "a2"));

        assertEquals("SOLD", dto.getSeats().get(0).getStatus());
        assertEquals("SOLD", dto.getSeats().get(1).getStatus());
        ArgumentCaptor<PartnerEvent> event = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(service.events).publishAfterCommit(event.capture());
        assertEquals(PartnerEventType.SEATS_CHANGED, event.getValue().getType());
        assertEquals(Arrays.asList("A1", "A2"), event.getValue().getSeats());
    }

    @Test
    public void unavailableSeatAtBoxOfficeNotifiesNothing() {
        service.sellAtBoxOffice(1L, Collections.singletonList("A1"));
        reset(service.events);
        ReservationServiceTest.assertError(9003, () -> service.sellAtBoxOffice(1L, Arrays.asList("A2", "A1")));
        verifyZeroInteractions(service.events);
    }

    @Test
    public void cancelReleasesOpenReservationsAndNotifiesOnce() {
        ReservationEntity open = ReservationEntity.reserve(showtime, SeatSelection.of(Collections.singletonList("A1")),
                LOCAL_NOW, LOCAL_NOW.plusMinutes(10), null);
        when(service.reservationRepository.findByShowtime_IdAndStatus(1L, ReservationStatus.RESERVED))
                .thenReturn(Collections.singletonList(open));

        assertEquals("CANCELED", service.cancel(1L).getStatus());
        assertEquals(ReservationStatus.RELEASED, open.getStatus());
        assertEquals(SeatStatus.AVAILABLE, showtime.getSeats().get(0).getStatus());

        service.cancel(1L);
        ArgumentCaptor<PartnerEvent> event = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(service.events, times(1)).publishAfterCommit(event.capture());
        assertEquals(PartnerEventType.SHOWTIME_CANCELED, event.getValue().getType());
        verify(service.reservationRepository, times(1)).findByShowtime_IdAndStatus(any(), any());
    }

    @Test
    public void createSavesAShowtimeWithTheRoomAndDefaultTicketTypes() {
        when(service.repository.save(any(ShowtimeEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ShowtimeDetailDto dto = service.create("Scenario", "Room 9", LocalDateTime.of(2026, 12, 24, 20, 0), 95,
                Money.of("20.00"), RoomLayout.of(2, 3));

        assertEquals("Scenario", dto.getMovieTitle());
        /*spec 033: the end of the showtime is told to the platform*/
        assertEquals(LocalDateTime.of(2026, 12, 24, 21, 35), dto.getEndsAt());
        assertEquals("SCHEDULED", dto.getStatus());
        assertEquals(6, dto.getSeats().size());
        assertEquals(5, dto.getTicketTypes().size());
        verifyZeroInteractions(service.events);
    }

    @Test
    public void unknownShowtime() {
        ReservationServiceTest.assertError(9001, () -> service.get(2L));
    }
}
