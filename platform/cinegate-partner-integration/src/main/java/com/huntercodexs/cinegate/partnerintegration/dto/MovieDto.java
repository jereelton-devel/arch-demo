package com.huntercodexs.cinegate.partnerintegration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Movie", description = "Movie sheet sent by the partner (spec 036, R14); every field optional, "
        + "invalid fields are dropped (null)")
public class MovieDto {

    @Schema(example = "The Last Algorithm")
    private String originalTitle;

    @Schema(example = "A deactivated AI finds one last line of code.")
    private String synopsis;

    @Schema(description = "Brazilian age rating", allowableValues = {"L", "10", "12", "14", "16", "18"}, example = "12")
    private String ageRating;

    @Schema(example = "[\"Violência\"]")
    private List<String> contentDescriptors;

    @Schema(example = "[\"Ficção científica\", \"Drama\"]")
    private List<String> genres;

    @Schema(example = "Helena Vasconcelos")
    private String director;

    @Schema(example = "[\"Rafael Monteiro\", \"Lúcia Andrade\"]")
    private List<String> cast;

    @Schema(example = "Brasil")
    private String country;

    @Schema(example = "2026")
    private Integer releaseYear;

    @Schema(example = "Distribuidora Demo")
    private String distributor;

    @Schema(description = "MP4/WebM video or a page, http(s)",
            example = "http://localhost:4300/media/banners/microsservicos-em-marte.webm")
    private String trailerUrl;
}
