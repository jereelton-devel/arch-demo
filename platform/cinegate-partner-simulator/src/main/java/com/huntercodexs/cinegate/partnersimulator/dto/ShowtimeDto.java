package com.huntercodexs.cinegate.partnersimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Showtime")
public class ShowtimeDto {

    private Long id;
    private String movieTitle;
    private String room;
    private LocalDateTime startsAt;

    @Schema(description = "End of the showtime, UTC (spec 033)")
    private LocalDateTime endsAt;

    @Schema(description = "Full price (INTEIRA) of one seat (BRL)", example = "32.00")
    private BigDecimal price;

    @Schema(example = "SCHEDULED", allowableValues = {"SCHEDULED", "CANCELED"})
    private String status;

    @Schema(description = "Ticket types offered in the showtime, with their prices")
    private List<TicketTypeDto> ticketTypes;

    @Schema(description = "Poster (portrait image) of the movie, spec 036; null = none",
            example = "http://localhost:4300/media/posters/o-ultimo-algoritmo.png")
    private String posterUrl;

    @Schema(description = "Banner (landscape image, animation or video) of the movie, spec 036; null = none",
            example = "http://localhost:4300/media/banners/o-ultimo-algoritmo.png")
    private String bannerUrl;

    @Schema(description = "Movie sheet sent by the partner, spec 036 (R14); null = none")
    private MovieDetailsDto movie;
}
