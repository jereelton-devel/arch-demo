package com.huntercodexs.cinegate.partnerintegration.domain;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

/** Spec 036, R14: the sheet of the partner is passed on sanitized, never refused. */
public class MovieDetailsTest {

    @Test
    public void validFieldsAreKeptTrimmed() {
        MovieDetails movie = MovieDetails.sanitized().originalTitle(" Original ").ageRating(" l ").releaseYear(2026)
                .trailerUrl("https://cdn.example.com/t.mp4").build();
        assertEquals("Original", movie.getOriginalTitle());
        assertEquals("L", movie.getAgeRating());
        assertEquals(Integer.valueOf(2026), movie.getReleaseYear());
        assertEquals("https://cdn.example.com/t.mp4", movie.getTrailerUrl());
        assertSame(movie, movie.orNull());
    }

    @Test
    public void invalidFieldsBecomeNullAndListsKeepTheValidItemsUpToTheLimit() {
        List<String> cast = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            cast.add("Ator " + i);
        }
        cast.add(1, "  ");
        StringBuilder longText = new StringBuilder();
        while (longText.length() <= 2000) {
            longText.append("texto ");
        }
        MovieDetails movie = MovieDetails.sanitized()
                .synopsis(longText.toString())
                .ageRating("15")
                .cast(cast)
                .genres(Arrays.asList("Drama", null, "Suspense"))
                .releaseYear(3000)
                .trailerUrl("data:video/mp4;base64,AAA")
                .build();
        assertNull(movie.getSynopsis());
        assertNull(movie.getAgeRating());
        assertEquals(20, movie.getCast().size());
        assertEquals("Ator 1", movie.getCast().get(1));
        assertEquals(Arrays.asList("Drama", "Suspense"), movie.getGenres());
        assertNull(movie.getReleaseYear());
        assertNull(movie.getTrailerUrl());
    }

    @Test
    public void nothingValidIsNoSheet() {
        assertNull(MovieDetails.sanitized().ageRating("99").country(" ").build().orNull());
    }
}
