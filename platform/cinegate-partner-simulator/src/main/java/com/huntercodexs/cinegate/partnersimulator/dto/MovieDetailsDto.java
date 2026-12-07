package com.huntercodexs.cinegate.partnersimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Movie Details", description = "Movie sheet sent with the showtime (spec 036, R14); every field is "
        + "optional; an invalid sheet is refused with 9023")
public class MovieDetailsDto {

    @Schema(description = "Original title (at most 160)", example = "The Last Algorithm")
    private String originalTitle;

    @Schema(description = "Synopsis (at most 2000)", example = "A deactivated AI finds one last line of code.")
    private String synopsis;

    @Schema(description = "Brazilian age rating (ClassInd)", allowableValues = {"L", "10", "12", "14", "16", "18"},
            example = "14")
    private String ageRating;

    @Schema(description = "Content descriptors of the age rating (up to 10, at most 60 each)",
            example = "[\"Violência\"]")
    private List<String> contentDescriptors;

    @Schema(description = "Genres (up to 5, at most 40 each)", example = "[\"Ficção científica\", \"Suspense\"]")
    private List<String> genres;

    @Schema(description = "Director(s) (at most 160)", example = "Helena Vasconcelos")
    private String director;

    @Schema(description = "Cast (up to 20, at most 80 each)", example = "[\"Rafael Monteiro\", \"Lúcia Andrade\"]")
    private List<String> cast;

    @Schema(description = "Country of production (at most 60)", example = "Brasil")
    private String country;

    @Schema(description = "Release year (1888 to 2100)", example = "2026")
    private Integer releaseYear;

    @Schema(description = "Distributor (at most 80)", example = "Distribuidora Demo")
    private String distributor;

    @Schema(description = "Trailer: MP4/WebM video or a page, http(s), at most 500",
            example = "http://localhost:4300/media/banners/microsservicos-em-marte.webm")
    private String trailerUrl;
}
