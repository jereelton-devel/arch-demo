package com.huntercodexs.cinegate.partnersimulator.domain;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

/** Spec 036, R14: movie sheet sent by the partner, every field optional. */
public class MovieDetailsTest {

    @Test
    public void fullSheetIsKeptTrimmed() {
        MovieDetails movie = MovieDetails.builder()
                .originalTitle(" The Last Algorithm ")
                .synopsis("A deactivated AI finds one last line of code.")
                .ageRating("l")
                .contentDescriptors(Arrays.asList("Violência", " ", "Linguagem imprópria"))
                .genres(Arrays.asList("Ficção científica", "Suspense"))
                .director("Helena Vasconcelos")
                .cast(Arrays.asList("Rafael Monteiro", "Lúcia Andrade"))
                .country("Brasil")
                .releaseYear(2026)
                .distributor("Distribuidora Demo")
                .trailerUrl("http://localhost:4300/media/banners/x.webm")
                .build();

        assertEquals("The Last Algorithm", movie.getOriginalTitle());
        assertEquals("L", movie.getAgeRating());
        assertEquals(Arrays.asList("Violência", "Linguagem imprópria"), movie.getContentDescriptors());
        assertEquals(Integer.valueOf(2026), movie.getReleaseYear());
        assertEquals("http://localhost:4300/media/banners/x.webm", movie.getTrailerUrl());
        assertFalse(movie.isEmpty());
    }

    @Test
    public void nothingSentIsAnEmptySheet() {
        MovieDetails movie = MovieDetails.builder().synopsis("  ").genres(Collections.singletonList("")).build();
        assertTrue(movie.isEmpty());
        assertNull(movie.getSynopsis());
        assertNull(movie.getGenres());
    }

    @Test
    public void partialSheetIsValid() {
        MovieDetails movie = MovieDetails.builder().synopsis("Só a sinopse.").build();
        assertEquals("Só a sinopse.", movie.getSynopsis());
        assertNull(movie.getAgeRating());
        assertNull(movie.getCast());
    }

    @Test
    public void invalidFieldsAreRefused() {
        invalid(MovieDetails.builder().ageRating("15"));
        invalid(MovieDetails.builder().releaseYear(1700));
        invalid(MovieDetails.builder().synopsis(repeat(2001)));
        invalid(MovieDetails.builder().originalTitle(repeat(161)));
        invalid(MovieDetails.builder().genres(Arrays.asList("a", "b", "c", "d", "e", "f")));
        invalid(MovieDetails.builder().cast(Collections.singletonList("Linha\nquebrada")));
        invalid(MovieDetails.builder().trailerUrl("javascript:alert(1)"));
    }

    private static void invalid(MovieDetails.Builder builder) {
        try {
            builder.build();
            fail("expected an invalid sheet");
        } catch (IllegalArgumentException expected) {
            /*refused*/
        }
    }

    private static String repeat(int length) {
        StringBuilder text = new StringBuilder();
        while (text.length() < length) {
            text.append('a');
        }
        return text.toString();
    }
}
