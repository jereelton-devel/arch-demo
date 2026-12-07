package com.huntercodexs.cinegate.partnerintegration.domain;

import lombok.Builder;
import lombok.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Movie sheet sent by the partner with the showtime (spec 036, R14). Every field is optional. The platform only passes
 * it on: a field that does not fit the contract is dropped (null), lists keep only their valid items up to the limit,
 * and the showtime is never refused because of the sheet.
 */
@Value
public class MovieDetails {

    public static final List<String> AGE_RATINGS = Collections.unmodifiableList(
            Arrays.asList("L", "10", "12", "14", "16", "18"));

    String originalTitle;
    String synopsis;
    String ageRating;
    List<String> contentDescriptors;
    List<String> genres;
    String director;
    List<String> cast;
    String country;
    Integer releaseYear;
    String distributor;
    String trailerUrl;

    @Builder(builderMethodName = "sanitized")
    private MovieDetails(String originalTitle, String synopsis, String ageRating, List<String> contentDescriptors,
                         List<String> genres, String director, List<String> cast, String country,
                         Integer releaseYear, String distributor, String trailerUrl) {
        this.originalTitle = text(originalTitle, 160);
        this.synopsis = text(synopsis, 2000);
        String rating = ageRating == null ? null : ageRating.trim().toUpperCase(Locale.ROOT);
        this.ageRating = AGE_RATINGS.contains(rating) ? rating : null;
        this.contentDescriptors = list(contentDescriptors, 10, 60);
        this.genres = list(genres, 5, 40);
        this.director = text(director, 160);
        this.cast = list(cast, 20, 80);
        this.country = text(country, 60);
        this.releaseYear = releaseYear != null && releaseYear >= 1888 && releaseYear <= 2100 ? releaseYear : null;
        this.distributor = text(distributor, 80);
        this.trailerUrl = MediaUrl.sanitize(trailerUrl);
    }

    /** The sheet, or null when no field survived. */
    public MovieDetails orNull() {
        boolean empty = originalTitle == null && synopsis == null && ageRating == null && contentDescriptors == null
                && genres == null && director == null && cast == null && country == null && releaseYear == null
                && distributor == null && trailerUrl == null;
        return empty ? null : this;
    }

    private static String text(String value, int max) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        return text.isEmpty() || text.length() > max ? null : text;
    }

    private static List<String> list(List<String> values, int maxItems, int maxLength) {
        if (values == null) {
            return null;
        }
        List<String> items = new ArrayList<>();
        for (String value : values) {
            String item = text(value, maxLength);
            if (item != null && items.size() < maxItems) {
                items.add(item);
            }
        }
        return items.isEmpty() ? null : Collections.unmodifiableList(items);
    }
}
