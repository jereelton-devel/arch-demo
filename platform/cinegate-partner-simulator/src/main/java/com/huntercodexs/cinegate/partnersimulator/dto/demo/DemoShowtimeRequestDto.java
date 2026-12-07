package com.huntercodexs.cinegate.partnersimulator.dto.demo;

import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Demo Showtime Request", description = "Every field is optional (defaults in parentheses)")
public class DemoShowtimeRequestDto {

    @Schema(description = "Movie title (Demo Movie)", example = "Scenario Test Movie")
    @Size(min = 1, max = 160)
    private String movieTitle;

    @Schema(description = "Room (Demo Room)", example = "Room 9")
    @Size(min = 1, max = 40)
    private String room;

    @Schema(description = "Start, UTC (tomorrow at 20:00)", example = "2026-12-24T20:00:00")
    private LocalDateTime startsAt;

    @Schema(description = "Length in minutes (120); the end is startsAt + duration (spec 033)", example = "120")
    @Min(1)
    @Max(600)
    private Integer durationMinutes;

    @Schema(description = "Full price (30.00)", example = "30.00")
    @DecimalMin("0.01")
    private BigDecimal price;

    @Schema(description = "Rows A, B, C... (5)", example = "5")
    @Min(1)
    @Max(26)
    private Integer rows;

    @Schema(description = "Seats per row (8)", example = "8")
    @Min(1)
    @Max(99)
    private Integer seatsPerRow;

    @Schema(description = "Poster URL, http(s) (none)", example = "http://localhost:4300/media/posters/cache-invalido.png")
    @Size(max = 500)
    private String posterUrl;

    @Schema(description = "Banner URL: image, GIF or MP4/WebM video, http(s) (none)",
            example = "http://localhost:4300/media/banners/cache-invalido.png")
    @Size(max = 500)
    private String bannerUrl;

    @Schema(description = "Movie sheet, every field optional (none); invalid = 9023")
    private MovieDetailsDto movie;
}
