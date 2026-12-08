package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantTesting;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnersimulator.config.security.ApiKeyInterceptor;
import com.huntercodexs.cinegate.partnersimulator.demo.DemoSettings;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultInterceptor;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultRegistry;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ShowtimeDetailDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PlatformNotifier;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import com.huntercodexs.cinegate.partnersimulator.service.ShowtimeService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the demo controls (spec 022) and the injected faults applied to the partner operations. Real
 * FaultRegistry, DemoSettings and interceptors; services and the platform notifier are mocked.
 */
public class DemoFlowTest {

    private static final String API = "/partner-simulator/api";
    private static final String KEY = TenantTesting.DEMO.getApiKey();
    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");

    private ShowtimeService showtimes;
    private ReservationService reservations;
    private PlatformNotifier notifier;
    private FaultRegistry faults;
    private DemoSettings settings;
    private DemoController demo;
    private MockMvc mvc;

    @Before
    public void setUp() {
        showtimes = mock(ShowtimeService.class);
        reservations = mock(ReservationService.class);
        notifier = mock(PlatformNotifier.class);
        faults = new FaultRegistry();
        settings = new DemoSettings(10);

        demo = new DemoController();
        demo.showtimes = showtimes;
        demo.reservations = reservations;
        demo.faults = faults;
        demo.settings = settings;
        demo.notifier = notifier;
        demo.clock = Clock.fixed(NOW, ZoneOffset.UTC);
        demo.enabled = true;

        ShowtimeController showtimeController = new ShowtimeController();
        showtimeController.service = showtimes;
        ReservationController reservationController = new ReservationController();
        reservationController.service = reservations;

        mvc = MockMvcBuilders.standaloneSetup(demo, showtimeController, reservationController)
                .addPlaceholderValue("api.prefix", API)
                .addMappedInterceptors(new String[]{API + "/**"}, new ApiKeyInterceptor(TenantTesting.tenants()))
                .addMappedInterceptors(new String[]{API + "/**"}, new FaultInterceptor(faults, API))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder keyed(MockHttpServletRequestBuilder builder) {
        return builder.header("X-Api-Key", KEY);
    }

    private static ReservationDto reservation() {
        ReservationDto dto = new ReservationDto();
        dto.setCode("r-1");
        dto.setShowtimeId(1L);
        dto.setSeats(Arrays.asList("A1"));
        dto.setStatus("RESERVED");
        dto.setExpiresAt(LocalDateTime.of(2026, 12, 6, 12, 10));
        return dto;
    }

    private void putFault(String body) throws Exception {
        mvc.perform(json(put(API + "/demo/faults"), body)).andExpect(status().isOk());
    }

    @Test
    public void demoControlsNeedTheApiKey() throws Exception {
        mvc.perform(get(API + "/demo/faults"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(9005));
    }

    @Test
    public void disabledDemoControlsAreForbidden() throws Exception {
        demo.enabled = false;
        mvc.perform(keyed(get(API + "/demo/faults")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(9010));
        mvc.perform(json(post(API + "/demo/showtimes"), "{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(9010));
        verifyZeroInteractions(showtimes);
    }

    @Test
    public void createShowtimeWithDefaults() throws Exception {
        ShowtimeDetailDto created = new ShowtimeDetailDto();
        created.setId(7L);
        when(showtimes.create(any(), any(), any(), anyInt(), any(), any(), any(), any(), any())).thenReturn(created);

        mvc.perform(json(post(API + "/demo/showtimes"), "{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));

        ArgumentCaptor<Money> price = ArgumentCaptor.forClass(Money.class);
        ArgumentCaptor<RoomLayout> layout = ArgumentCaptor.forClass(RoomLayout.class);
        verify(showtimes).create(eq("Demo Movie"), eq("Demo Room"), eq(LocalDateTime.of(2026, 12, 7, 20, 0)), eq(120),
                price.capture(), layout.capture(), isNull(), isNull(), isNull());
        assertEquals(Money.of("30.00"), price.getValue());
        assertEquals(40, layout.getValue().seatCodes().size());
    }

    @Test
    public void createShowtimeWithChosenValues() throws Exception {
        when(showtimes.create(any(), any(), any(), anyInt(), any(), any(), any(), any(), any())).thenReturn(new ShowtimeDetailDto());

        mvc.perform(json(post(API + "/demo/showtimes"), "{\"movieTitle\":\"Scenario\",\"room\":\"Room 9\","
                + "\"startsAt\":\"2026-12-24T19:30:00\",\"durationMinutes\":95,\"price\":\"20.00\",\"rows\":2,"
                + "\"seatsPerRow\":3}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<RoomLayout> layout = ArgumentCaptor.forClass(RoomLayout.class);
        verify(showtimes).create(eq("Scenario"), eq("Room 9"), eq(LocalDateTime.of(2026, 12, 24, 19, 30)), eq(95),
                eq(Money.of("20.00")), layout.capture(), isNull(), isNull(), isNull());
        assertEquals(6, layout.getValue().seatCodes().size());
    }

    @Test
    public void showtimeMediaIsChangedBySpec036() throws Exception {
        ShowtimeDetailDto changed = new ShowtimeDetailDto();
        changed.setId(7L);
        changed.setPosterUrl("http://localhost:4300/media/posters/x.png");
        when(showtimes.updateMedia(7L, "http://localhost:4300/media/posters/x.png", null)).thenReturn(changed);

        mvc.perform(json(put(API + "/demo/showtimes/7/media"),
                        "{\"posterUrl\":\"http://localhost:4300/media/posters/x.png\",\"bannerUrl\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posterUrl").value("http://localhost:4300/media/posters/x.png"));

        StringBuilder tooLong = new StringBuilder("http://h/");
        while (tooLong.length() <= 500) {
            tooLong.append('a');
        }
        mvc.perform(json(put(API + "/demo/showtimes/7/media"), "{\"bannerUrl\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));

        demo.enabled = false;
        mvc.perform(json(put(API + "/demo/showtimes/7/media"), "{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(9010));
    }

    @Test
    public void createShowtimePassesTheMedia() throws Exception {
        when(showtimes.create(any(), any(), any(), anyInt(), any(), any(), any(), any(), any())).thenReturn(new ShowtimeDetailDto());
        mvc.perform(json(post(API + "/demo/showtimes"), "{\"posterUrl\":\"https://cdn/p.png\","
                + "\"bannerUrl\":\"https://cdn/b.mp4\"}"))
                .andExpect(status().isCreated());
        verify(showtimes).create(any(), any(), any(), anyInt(), any(), any(), eq("https://cdn/p.png"),
                eq("https://cdn/b.mp4"), isNull());
    }

    @Test
    public void createShowtimePassesTheMovieSheetBySpec036() throws Exception {
        when(showtimes.create(any(), any(), any(), anyInt(), any(), any(), any(), any(), any()))
                .thenReturn(new ShowtimeDetailDto());
        mvc.perform(json(post(API + "/demo/showtimes"), "{\"movie\":{\"synopsis\":\"Sinopse.\",\"ageRating\":\"12\","
                + "\"genres\":[\"Drama\"]}}"))
                .andExpect(status().isCreated());
        ArgumentCaptor<MovieDetailsDto> movie = ArgumentCaptor.forClass(MovieDetailsDto.class);
        verify(showtimes).create(any(), any(), any(), anyInt(), any(), any(), isNull(), isNull(), movie.capture());
        assertEquals("Sinopse.", movie.getValue().getSynopsis());
        assertEquals("12", movie.getValue().getAgeRating());
        assertEquals(Collections.singletonList("Drama"), movie.getValue().getGenres());
    }

    @Test
    public void movieSheetIsChangedBySpec036() throws Exception {
        MovieDetailsDto sheet = new MovieDetailsDto();
        sheet.setSynopsis("Sinopse.");
        sheet.setReleaseYear(2026);
        ShowtimeDetailDto changed = new ShowtimeDetailDto();
        changed.setId(7L);
        changed.setMovie(sheet);
        when(showtimes.updateMovie(eq(7L), any())).thenReturn(changed);

        mvc.perform(json(put(API + "/demo/showtimes/7/movie"), "{\"synopsis\":\"Sinopse.\",\"releaseYear\":2026}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movie.synopsis").value("Sinopse."))
                .andExpect(jsonPath("$.movie.releaseYear").value(2026));

        when(showtimes.updateMovie(eq(7L), any())).thenThrow(new ApiException(ApiError.INVALID_MOVIE_DETAILS));
        mvc.perform(json(put(API + "/demo/showtimes/7/movie"), "{\"ageRating\":\"15\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9023));

        demo.enabled = false;
        mvc.perform(json(put(API + "/demo/showtimes/7/movie"), "{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(9010));
    }

    @Test
    public void invalidShowtimeIsRejected() throws Exception {
        mvc.perform(json(post(API + "/demo/showtimes"), "{\"rows\":27}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        verifyZeroInteractions(showtimes);
    }

    @Test
    public void injectedErrorAnswersTheStatusOnlyTheChosenTimes() throws Exception {
        when(reservations.reserve(any(), any())).thenReturn(reservation());
        putFault("{\"operation\":\"RESERVE\",\"mode\":\"ERROR\",\"status\":503,\"times\":1}");

        mvc.perform(keyed(get(API + "/demo/faults")))
                .andExpect(jsonPath("$[0].operation").value("RESERVE"))
                .andExpect(jsonPath("$[0].status").value(503))
                .andExpect(jsonPath("$[0].times").value(1));

        String body = "{\"showtimeId\":1,\"seats\":[\"A1\"]}";
        mvc.perform(json(post(API + "/reservations"), body))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value(9012));
        mvc.perform(json(post(API + "/reservations"), body)).andExpect(status().isCreated());

        verify(reservations, times(1)).reserve(any(), any());
        mvc.perform(keyed(get(API + "/demo/faults"))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    public void injectedRejectionIsTheBusinessErrorOfTheOperation() throws Exception {
        putFault("{\"operation\":\"CONFIRM\",\"mode\":\"REJECT\"}");
        mvc.perform(keyed(post(API + "/reservations/r-1/confirm")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9007));

        putFault("{\"operation\":\"RESERVE\",\"mode\":\"REJECT\"}");
        mvc.perform(json(post(API + "/reservations"), "{\"showtimeId\":1,\"seats\":[\"A1\"]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9003));

        putFault("{\"operation\":\"RELEASE\",\"mode\":\"REJECT\"}");
        mvc.perform(keyed(post(API + "/reservations/r-1/release")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9006));

        putFault("{\"operation\":\"SHOWTIME\",\"mode\":\"REJECT\"}");
        mvc.perform(keyed(get(API + "/showtimes/1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(9001));

        verifyZeroInteractions(reservations);
        verifyZeroInteractions(showtimes);
    }

    @Test
    public void injectedDelayAnswersNormallyAfterTheDelay() throws Exception {
        when(showtimes.list()).thenReturn(Collections.emptyList());
        putFault("{\"operation\":\"SHOWTIMES\",\"mode\":\"DELAY\",\"delayMs\":200}");

        long start = System.nanoTime();
        mvc.perform(keyed(get(API + "/showtimes"))).andExpect(status().isOk());
        assertTrue((System.nanoTime() - start) / 1_000_000 >= 200);
        verify(showtimes).list();
    }

    @Test
    public void faultOfAnotherOperationDoesNotApply() throws Exception {
        when(showtimes.list()).thenReturn(Collections.emptyList());
        putFault("{\"operation\":\"RESERVE\",\"mode\":\"ERROR\"}");
        mvc.perform(keyed(get(API + "/showtimes"))).andExpect(status().isOk());
    }

    @Test
    public void clearingTheFaultsRestoresTheNormalBehavior() throws Exception {
        when(showtimes.list()).thenReturn(Collections.emptyList());
        putFault("{\"operation\":\"SHOWTIMES\",\"mode\":\"ERROR\"}");
        putFault("{\"operation\":\"CONFIRM\",\"mode\":\"REJECT\"}");

        mvc.perform(keyed(delete(API + "/demo/faults/SHOWTIMES"))).andExpect(status().isNoContent());
        mvc.perform(keyed(get(API + "/showtimes"))).andExpect(status().isOk());
        mvc.perform(keyed(get(API + "/demo/faults"))).andExpect(jsonPath("$.length()").value(1));

        mvc.perform(keyed(delete(API + "/demo/faults"))).andExpect(status().isNoContent());
        mvc.perform(keyed(get(API + "/demo/faults"))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    public void invalidFaultIsRejected() throws Exception {
        mvc.perform(json(put(API + "/demo/faults"), "{\"operation\":\"RESERVE\",\"mode\":\"DELAY\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        mvc.perform(json(put(API + "/demo/faults"), "{\"operation\":\"NOPE\",\"mode\":\"ERROR\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        mvc.perform(json(put(API + "/demo/faults"), "{\"operation\":\"RESERVE\",\"mode\":\"ERROR\",\"status\":200}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        assertTrue(faults.list().isEmpty());
    }

    @Test
    public void holdSecondsCanBeChangedAndRestored() throws Exception {
        mvc.perform(keyed(get(API + "/demo/settings")))
                .andExpect(jsonPath("$.holdSeconds").doesNotExist())
                .andExpect(jsonPath("$.effectiveHoldSeconds").value(600))
                /*spec 036: the cinema of the key, shown by the back-office*/
                .andExpect(jsonPath("$.cinemaCode").value("CINE-DEMO"))
                .andExpect(jsonPath("$.cinemaName").value("Cine Demo"))
                .andExpect(jsonPath("$.cinemaDistrict").value("Bela Vista"))
                .andExpect(jsonPath("$.cinemaCity").value("S\u00e3o Paulo"))
                .andExpect(jsonPath("$.cinemaState").value("SP"));

        /*the other cinema of the simulator: its own name and city*/
        mvc.perform(get(API + "/demo/settings").header("X-Api-Key", TenantTesting.CENTRO.getApiKey()))
                .andExpect(jsonPath("$.cinemaName").value("Cine Demo Centro"))
                .andExpect(jsonPath("$.cinemaDistrict").value("Centro"))
                .andExpect(jsonPath("$.cinemaCity").value("Rio de Janeiro"))
                .andExpect(jsonPath("$.cinemaState").value("RJ"));

        mvc.perform(json(put(API + "/demo/settings"), "{\"holdSeconds\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holdSeconds").value(3))
                .andExpect(jsonPath("$.effectiveHoldSeconds").value(3));
        assertEquals(3, settings.hold().getSeconds());

        mvc.perform(json(put(API + "/demo/settings"), "{\"holdSeconds\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));

        mvc.perform(json(put(API + "/demo/settings"), "{\"holdSeconds\":null}"))
                .andExpect(jsonPath("$.effectiveHoldSeconds").value(600));
    }

    @Test
    public void expireNowExpiresTheDueReservations() throws Exception {
        when(reservations.dueReservationCodes()).thenReturn(Arrays.asList("r-1", "r-2", "r-3"));
        when(reservations.expire("r-1")).thenReturn(true);
        when(reservations.expire("r-2")).thenThrow(new IllegalStateException("concurrent"));
        when(reservations.expire("r-3")).thenReturn(true);

        mvc.perform(keyed(post(API + "/demo/expirations")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expired").value(2));
    }

    @Test
    public void replaySendsTheSameEventAgain() throws Exception {
        PartnerEvent event = PartnerEvent.showtimeCanceled(NOW, 1L);
        when(notifier.recent()).thenReturn(Collections.singletonList(event));
        when(notifier.recent(event.getEventId())).thenReturn(Optional.of(event));
        when(notifier.sendOnce(event, true, 0)).thenReturn(new PlatformNotifier.Delivery(true, 200, "{\"status\":\"DUPLICATE\"}"));

        mvc.perform(keyed(get(API + "/demo/events")))
                .andExpect(jsonPath("$[0].eventId").value(event.getEventId()));
        mvc.perform(keyed(post(API + "/demo/events/" + event.getEventId() + "/replay")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.eventId").value(event.getEventId()))
                .andExpect(jsonPath("$.delivered").value(true))
                .andExpect(jsonPath("$.platformStatus").value(200));
    }

    @Test
    public void replayOfAnUnknownEventIsNotFound() throws Exception {
        when(notifier.recent("missing")).thenReturn(Optional.empty());
        mvc.perform(keyed(post(API + "/demo/events/missing/replay")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(9011));
        verify(notifier, never()).sendOnce(any(), anyBoolean(), anyLong());
    }

    @Test
    public void customEventWithWrongSignatureAndOldTimestamp() throws Exception {
        when(notifier.sendOnce(any(), eq(false), eq(-900L)))
                .thenReturn(new PlatformNotifier.Delivery(false, 401, "{\"errorCode\":8010}"));

        mvc.perform(json(post(API + "/demo/events"), "{\"eventId\":\"demo-1\",\"type\":\"SEATS_CHANGED\","
                + "\"showtimeId\":3,\"seats\":[\"C3\"],\"occurredAt\":\"2026-12-01T10:00:00Z\","
                + "\"validSignature\":false,\"timestampSkewSeconds\":-900}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delivered").value(false))
                .andExpect(jsonPath("$.platformStatus").value(401));

        ArgumentCaptor<PartnerEvent> event = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(notifier).sendOnce(event.capture(), eq(false), eq(-900L));
        assertEquals("demo-1", event.getValue().getEventId());
        assertEquals(PartnerEventType.SEATS_CHANGED, event.getValue().getType());
        assertEquals("3", event.getValue().getShowtimeId());
        assertEquals("2026-12-01T10:00:00Z", event.getValue().getOccurredAt());
        assertEquals(Collections.singletonList("C3"), event.getValue().getSeats());
    }

    @Test
    public void customEventDefaultsToNowAndAValidSignature() throws Exception {
        when(notifier.sendOnce(any(), eq(true), eq(0L))).thenReturn(new PlatformNotifier.Delivery(true, 200, "{}"));

        mvc.perform(json(post(API + "/demo/events"), "{\"type\":\"SHOWTIME_CANCELED\",\"showtimeId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.occurredAt").value("2026-12-06T12:00:00Z"))
                .andExpect(jsonPath("$.event.eventId").exists());
    }

    @Test
    public void invalidCustomEventIsRejected() throws Exception {
        mvc.perform(json(post(API + "/demo/events"), "{\"type\":\"SHOWTIME_CANCELED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        mvc.perform(json(post(API + "/demo/events"), "{\"type\":\"SHOWTIME_CANCELED\",\"showtimeId\":3,"
                + "\"occurredAt\":\"yesterday\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        verifyZeroInteractions(notifier);
    }
}
