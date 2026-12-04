package com.huntercodexs.archdemo.order.domain;

import lombok.Value;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What the order needs to know about a partner showtime: data copied into the order, the ticket types offered and
 * the seats currently RESERVED in the partner (used to check that a reservation is still alive).
 */
@Value
public class Showtime {
    ShowtimeId id;
    String movieTitle;
    LocalDateTime startsAt;
    /*full price (INTEIRA)*/
    Money price;
    List<TicketType> ticketTypes;
    Set<SeatCode> reservedSeats;

    public Showtime(ShowtimeId id, String movieTitle, LocalDateTime startsAt, Money price, List<TicketType> ticketTypes,
                    Set<SeatCode> reservedSeats) {
        this.id = id;
        this.movieTitle = movieTitle;
        this.startsAt = startsAt;
        this.price = price;
        this.ticketTypes = ticketTypes == null ? Collections.emptyList() : Collections.unmodifiableList(ticketTypes);
        this.reservedSeats = reservedSeats == null ? Collections.emptySet() : Collections.unmodifiableSet(reservedSeats);
    }

    public Optional<TicketType> ticketType(TicketTypeCode code) {
        return ticketTypes.stream().filter(type -> type.getCode().equals(code)).findFirst();
    }

    /** True when every seat of the selection is RESERVED in the partner. */
    public boolean holds(SeatSelection seats) {
        return reservedSeats.containsAll(seats.seats());
    }
}
