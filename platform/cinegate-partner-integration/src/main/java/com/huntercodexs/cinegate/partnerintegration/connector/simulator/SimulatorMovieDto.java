package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Movie sheet as returned by CINEGATE-PARTNER-SIMULATOR (spec 036, R14).
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SimulatorMovieDto {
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
}
