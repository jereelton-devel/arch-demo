package com.huntercodexs.cinegate.partnersimulator.config.demo;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantTesting;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.MovieDetails;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import org.junit.Before;
import org.junit.Test;

import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Map;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Spec 036: the demo movies receive the fictional sheets of demo/movies.json (R14) and the catalog renews itself. */
public class DemoDataLoaderTest {

    /*2026-12-09 01:00 UTC: the demo showtimes of 2026-12-08 are over*/
    private static final Instant NOW = Instant.parse("2026-12-09T01:00:00Z");

    private DemoDataLoader loader;
    private ShowtimeRepository repository;

    @Before
    public void setUp() {
        loader = new DemoDataLoader();
        loader.mediaBaseUrl = "http://media.test";
        loader.catalogLeadMinutes = 120;
        loader.clock = Clock.fixed(NOW, ZoneOffset.UTC);
        loader.tenants = TenantTesting.tenants();
        repository = mock(ShowtimeRepository.class);
        loader.repository = repository;
        when(repository.findByTenantAndMovieTitleInAndStartsAtAfter(any(), anyCollection(), any()))
                .thenReturn(Collections.emptyList());
    }

    @Test
    public void aCinemaWithoutUpcomingDemoShowtimesReceivesTomorrow() {
        assertEquals(2 * DemoDataLoader.MOVIES.size(), loader.ensureUpcomingCatalog());

        ArgumentCaptor<ShowtimeEntity> saved = ArgumentCaptor.forClass(ShowtimeEntity.class);
        verify(repository, times(2 * DemoDataLoader.MOVIES.size())).save(saved.capture());
        for (ShowtimeEntity showtime : saved.getAllValues()) {
            assertEquals(LocalDate.of(2026, 12, 10), showtime.getStartsAt().toLocalDate());
            assertNotNull(showtime.getBannerUrl());
            assertNotNull(showtime.getMovie());
        }
        assertEquals(DemoDataLoader.MOVIES.size(),
                saved.getAllValues().stream().filter(s -> "CINE-CENTRO".equals(s.getTenant())).count());
        /*only the demo movies, starting after now + lead time, count as upcoming*/
        verify(repository).findByTenantAndMovieTitleInAndStartsAtAfter(eq("CINE-DEMO"), anyCollection(),
                eq(LocalDateTime.of(2026, 12, 9, 3, 0)));
    }

    @Test
    public void everyDemoMovieWithAnUpcomingShowtimeKeepsTheCatalog() {
        List<ShowtimeEntity> all = DemoDataLoader.MOVIES.stream().map(movie -> showtime(movie.title))
                .collect(Collectors.toList());
        when(repository.findByTenantAndMovieTitleInAndStartsAtAfter(eq("CINE-DEMO"), anyCollection(), any()))
                .thenReturn(all);

        assertEquals(DemoDataLoader.MOVIES.size(), loader.ensureUpcomingCatalog());

        ArgumentCaptor<ShowtimeEntity> saved = ArgumentCaptor.forClass(ShowtimeEntity.class);
        verify(repository, times(DemoDataLoader.MOVIES.size())).save(saved.capture());
        assertTrue(saved.getAllValues().stream().allMatch(s -> "CINE-CENTRO".equals(s.getTenant())));
    }

    @Test
    public void aDemoMovieWhoseShowtimesAreOverIsRenewedAloneEvenIfTheOthersAreStillOnSale() {
        /*bug of 2026-12-09: the check was by cinema, so a movie whose showtimes ended earlier waited for the others and
        left the storefront in the meantime*/
        List<ShowtimeEntity> others = DemoDataLoader.MOVIES.stream()
                .filter(movie -> !"Cache Invalido".equals(movie.title))
                .map(movie -> showtime(movie.title))
                .collect(Collectors.toList());
        when(repository.findByTenantAndMovieTitleInAndStartsAtAfter(any(), anyCollection(), any())).thenReturn(others);

        assertEquals(2, loader.ensureUpcomingCatalog());

        ArgumentCaptor<ShowtimeEntity> saved = ArgumentCaptor.forClass(ShowtimeEntity.class);
        verify(repository, times(2)).save(saved.capture());
        for (ShowtimeEntity showtime : saved.getAllValues()) {
            assertEquals("Cache Invalido", showtime.getMovieTitle());
            assertEquals(LocalDate.of(2026, 12, 10), showtime.getStartsAt().toLocalDate());
            assertNotNull(showtime.getBannerUrl());
        }
    }

    @Test
    public void aCanceledDemoShowtimeIsNotUpcoming() {
        ShowtimeEntity canceled = showtime("Cache Invalido");
        canceled.cancel();
        List<ShowtimeEntity> found = Collections.singletonList(canceled);
        when(repository.findByTenantAndMovieTitleInAndStartsAtAfter(any(), anyCollection(), any())).thenReturn(found);

        assertEquals(2 * DemoDataLoader.MOVIES.size(), loader.ensureUpcomingCatalog());
    }

    private static ShowtimeEntity showtime(String title) {
        return ShowtimeEntity.create(title, "Sala 1", LocalDateTime.of(2026, 12, 10, 19, 0), Money.of("10"),
                RoomLayout.of(1, 1));
    }

    @Test
    public void everyDemoMovieHasAValidSheet() {
        Map<String, MovieDetailsDto> sheets = loader.movieSheets();
        for (DemoDataLoader.DemoMovie movie : DemoDataLoader.MOVIES) {
            assertTrue(movie.title, sheets.containsKey(movie.title));
            assertNotNull(movie.title, sheet(movie.title, sheets).getMovie());
        }
        assertEquals("http://media.test/banners/microsservicos-em-marte.webm",
                sheets.get("Microsservicos em Marte").getTrailerUrl());
        /*partial on purpose*/
        assertNull(sheets.get("Cache Invalido").getDirector());
    }

    @Test
    public void theSheetIsAddedOnlyToAShowtimeWithout() {
        Map<String, MovieDetailsDto> sheets = loader.movieSheets();
        ShowtimeEntity showtime = sheet("O Ultimo Algoritmo", sheets);
        assertEquals("12", showtime.getMovie().getAgeRating());

        showtime.movie(MovieDetails.builder().synopsis("Do parceiro.").build());
        assertFalse(loader.ensureDemoMovie(showtime, sheets));
        assertEquals("Do parceiro.", showtime.getMovie().getSynopsis());

        ShowtimeEntity other = ShowtimeEntity.create("Outro Filme", "Sala 9", LocalDateTime.of(2026, 12, 8, 20, 0),
                Money.of("10"), RoomLayout.of(1, 1));
        assertFalse(loader.ensureDemoMovie(other, sheets));
        assertNull(other.getMovie());
    }

    private ShowtimeEntity sheet(String title, Map<String, MovieDetailsDto> sheets) {
        ShowtimeEntity showtime = ShowtimeEntity.create(title, "Sala 1", LocalDateTime.of(2026, 12, 8, 20, 0),
                Money.of("10"), RoomLayout.of(1, 1));
        assertTrue(loader.ensureDemoMovie(showtime, sheets));
        return showtime;
    }
}
