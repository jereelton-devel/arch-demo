package com.huntercodexs.cinegate.partnerintegration.domain;

import lombok.Value;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Showtime in the platform contract. {@code seats} is empty when the partner listing does not include them;
 * {@code ticketTypes} are the types and prices defined by the partner ({@code price} = full price).
 */
@Value
public class Showtime {
    ShowtimeId id;
    String movieTitle;
    String room;
    LocalDateTime startsAt;
    Money price;
    List<TicketType> ticketTypes;
    List<Seat> seats;

    public Showtime(ShowtimeId id, String movieTitle, String room, LocalDateTime startsAt, Money price,
                    List<TicketType> ticketTypes, List<Seat> seats) {
        this.id = id;
        this.movieTitle = movieTitle;
        this.room = room;
        this.startsAt = startsAt;
        this.price = price;
        this.ticketTypes = ticketTypes == null ? Collections.emptyList() : Collections.unmodifiableList(ticketTypes);
        this.seats = seats == null ? Collections.emptyList() : Collections.unmodifiableList(seats);
    }
}
