package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Showtime as returned by CINEGATE-PARTNER-SIMULATOR (seats only in the detail).
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SimulatorShowtimeDto {
    private String id;
    private String movieTitle;
    private String room;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private BigDecimal price;
    private String posterUrl;
    private String bannerUrl;
    private SimulatorMovieDto movie;
    private List<SimulatorTicketTypeDto> ticketTypes = new ArrayList<>();
    private List<SimulatorSeatDto> seats = new ArrayList<>();
}
