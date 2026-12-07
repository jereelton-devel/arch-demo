package com.huntercodexs.cinegate.order.dto.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Showtime returned by CINEGATE-PARTNER-INTEGRATION (only the fields the order uses): ticket types and seat states.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class IntegrationShowtimeDto {
    private String id;
    private String movieTitle;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private BigDecimal price;
    private List<IntegrationTicketTypeDto> ticketTypes = new ArrayList<>();
    private List<IntegrationSeatDto> seats = new ArrayList<>();
}
