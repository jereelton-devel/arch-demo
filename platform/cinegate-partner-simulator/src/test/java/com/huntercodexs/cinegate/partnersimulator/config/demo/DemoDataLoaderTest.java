package com.huntercodexs.cinegate.partnersimulator.config.demo;

import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.MovieDetails;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.Assert.*;

/** Spec 036, R14: the demo movies receive the fictional sheets of demo/movies.json. */
public class DemoDataLoaderTest {

    private DemoDataLoader loader;

    @Before
    public void setUp() {
        loader = new DemoDataLoader();
        loader.mediaBaseUrl = "http://media.test";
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
