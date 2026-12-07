package com.huntercodexs.cinegate.partnerintegration.dto;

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
    @Schema(description = "Showtime id in the partner system", example = "1")
    private String id;
    private String movieTitle;
    private String room;
    private LocalDateTime startsAt;

    @Schema(description = "End of the showtime, UTC (spec 033); null if the partner does not tell it")
    private LocalDateTime endsAt;
    @Schema(description = "Full price (INTEIRA) of one seat (BRL)", example = "32.00")
    private BigDecimal price;

    @Schema(description = "Ticket types offered in the showtime, with their prices (defined by the partner)")
    private List<TicketTypeDto> ticketTypes;

    @Schema(description = "Poster (portrait image) sent by the partner, spec 036; null = none",
            example = "http://localhost:4300/media/posters/o-ultimo-algoritmo.png")
    private String posterUrl;

    @Schema(description = "Banner (landscape image, animation or MP4/WebM video) sent by the partner, spec 036; "
            + "null = none", example = "http://localhost:4300/media/banners/o-ultimo-algoritmo.gif")
    private String bannerUrl;

    @Schema(description = "Movie sheet sent by the partner, spec 036 (R14); null = none")
    private MovieDto movie;
}
