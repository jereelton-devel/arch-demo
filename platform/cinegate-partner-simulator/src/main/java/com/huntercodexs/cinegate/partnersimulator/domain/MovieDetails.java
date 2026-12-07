package com.huntercodexs.cinegate.partnersimulator.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Movie sheet sent by the partner with the showtime (spec 036, R14): every field is optional. Validated on creation
 * (IllegalArgumentException = invalid sheet); blank texts and empty lists become null.
 */
public final class MovieDetails {

    public static final List<String> AGE_RATINGS = Collections.unmodifiableList(
            Arrays.asList("L", "10", "12", "14", "16", "18"));

    public static final int ORIGINAL_TITLE_MAX = 160;
    public static final int SYNOPSIS_MAX = 2000;
    public static final int DESCRIPTORS_MAX = 10;
    public static final int DESCRIPTOR_MAX = 60;
    public static final int GENRES_MAX = 5;
    public static final int GENRE_MAX = 40;
    public static final int DIRECTOR_MAX = 160;
    public static final int CAST_MAX = 20;
    public static final int CAST_MEMBER_MAX = 80;
    public static final int COUNTRY_MAX = 60;
    public static final int DISTRIBUTOR_MAX = 80;
    public static final int YEAR_MIN = 1888;
    public static final int YEAR_MAX = 2100;

    private final String originalTitle;
    private final String synopsis;
    private final String ageRating;
    private final List<String> contentDescriptors;
    private final List<String> genres;
    private final String director;
    private final List<String> cast;
    private final String country;
    private final Integer releaseYear;
    private final String distributor;
    private final MediaUrl trailerUrl;

    private MovieDetails(Builder b) {
        this.originalTitle = text("originalTitle", b.originalTitle, ORIGINAL_TITLE_MAX);
        this.synopsis = text("synopsis", b.synopsis, SYNOPSIS_MAX);
        this.ageRating = ageRating(b.ageRating);
        this.contentDescriptors = list("contentDescriptors", b.contentDescriptors, DESCRIPTORS_MAX, DESCRIPTOR_MAX);
        this.genres = list("genres", b.genres, GENRES_MAX, GENRE_MAX);
        this.director = text("director", b.director, DIRECTOR_MAX);
        this.cast = list("cast", b.cast, CAST_MAX, CAST_MEMBER_MAX);
        this.country = text("country", b.country, COUNTRY_MAX);
        if (b.releaseYear != null && (b.releaseYear < YEAR_MIN || b.releaseYear > YEAR_MAX)) {
            throw new IllegalArgumentException("releaseYear");
        }
        this.releaseYear = b.releaseYear;
        this.distributor = text("distributor", b.distributor, DISTRIBUTOR_MAX);
        this.trailerUrl = MediaUrl.ofNullable(b.trailerUrl);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** True when no field was sent (the showtime has no sheet). */
    public boolean isEmpty() {
        return originalTitle == null && synopsis == null && ageRating == null && contentDescriptors == null
                && genres == null && director == null && cast == null && country == null && releaseYear == null
                && distributor == null && trailerUrl == null;
    }

    private static String text(String field, String value, int max) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        if (text.length() > max) {
            throw new IllegalArgumentException(field);
        }
        return text;
    }

    private static String ageRating(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String rating = value.trim().toUpperCase(java.util.Locale.ROOT);
        if (!AGE_RATINGS.contains(rating)) {
            throw new IllegalArgumentException("ageRating");
        }
        return rating;
    }

    /*items are stored one per line: a line break inside an item is invalid*/
    private static List<String> list(String field, List<String> values, int maxItems, int maxLength) {
        if (values == null) {
            return null;
        }
        List<String> items = new ArrayList<>();
        for (String value : values) {
            String item = text(field, value, maxLength);
            if (item == null) {
                continue;
            }
            if (item.contains("\n") || item.contains("\r")) {
                throw new IllegalArgumentException(field);
            }
            items.add(item);
        }
        if (items.size() > maxItems) {
            throw new IllegalArgumentException(field);
        }
        return items.isEmpty() ? null : Collections.unmodifiableList(items);
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public String getSynopsis() {
        return synopsis;
    }

    public String getAgeRating() {
        return ageRating;
    }

    public List<String> getContentDescriptors() {
        return contentDescriptors;
    }

    public List<String> getGenres() {
        return genres;
    }

    public String getDirector() {
        return director;
    }

    public List<String> getCast() {
        return cast;
    }

    public String getCountry() {
        return country;
    }

    public Integer getReleaseYear() {
        return releaseYear;
    }

    public String getDistributor() {
        return distributor;
    }

    public String getTrailerUrl() {
        return MediaUrl.valueOf(trailerUrl);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MovieDetails)) {
            return false;
        }
        MovieDetails other = (MovieDetails) o;
        return Objects.equals(originalTitle, other.originalTitle) && Objects.equals(synopsis, other.synopsis)
                && Objects.equals(ageRating, other.ageRating)
                && Objects.equals(contentDescriptors, other.contentDescriptors)
                && Objects.equals(genres, other.genres) && Objects.equals(director, other.director)
                && Objects.equals(cast, other.cast) && Objects.equals(country, other.country)
                && Objects.equals(releaseYear, other.releaseYear) && Objects.equals(distributor, other.distributor)
                && Objects.equals(getTrailerUrl(), other.getTrailerUrl());
    }

    @Override
    public int hashCode() {
        return Objects.hash(originalTitle, synopsis, ageRating, genres, director, releaseYear);
    }

    public static final class Builder {
        private String originalTitle;
        private String synopsis;
        private String ageRating;
        private List<String> contentDescriptors;
        private List<String> genres;
        private String director;
        private List<String> cast;
        private String country;
        private Integer releaseYear;
        private String distributor;
        private String trailerUrl;

        public Builder originalTitle(String value) {
            this.originalTitle = value;
            return this;
        }

        public Builder synopsis(String value) {
            this.synopsis = value;
            return this;
        }

        public Builder ageRating(String value) {
            this.ageRating = value;
            return this;
        }

        public Builder contentDescriptors(List<String> value) {
            this.contentDescriptors = value;
            return this;
        }

        public Builder genres(List<String> value) {
            this.genres = value;
            return this;
        }

        public Builder director(String value) {
            this.director = value;
            return this;
        }

        public Builder cast(List<String> value) {
            this.cast = value;
            return this;
        }

        public Builder country(String value) {
            this.country = value;
            return this;
        }

        public Builder releaseYear(Integer value) {
            this.releaseYear = value;
            return this;
        }

        public Builder distributor(String value) {
            this.distributor = value;
            return this;
        }

        public Builder trailerUrl(String value) {
            this.trailerUrl = value;
            return this;
        }

        public MovieDetails build() {
            return new MovieDetails(this);
        }
    }
}
