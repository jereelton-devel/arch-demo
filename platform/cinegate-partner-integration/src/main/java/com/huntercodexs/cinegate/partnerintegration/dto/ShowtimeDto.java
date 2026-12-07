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
}
