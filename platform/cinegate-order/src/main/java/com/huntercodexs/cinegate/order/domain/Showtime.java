package com.huntercodexs.cinegate.order.domain;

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
    /*end of the showtime told by the partner (spec 033); null if the partner does not tell it*/
    LocalDateTime endsAt;
    /*seats of the room and seats AVAILABLE now (spec 033: late sale only with the room free enough)*/
    int totalSeats;
    int availableSeats;
    /*full price (INTEIRA)*/
    Money price;
    List<TicketType> ticketTypes;
    Set<SeatCode> reservedSeats;

    public Showtime(ShowtimeId id, String movieTitle, LocalDateTime startsAt, Money price, List<TicketType> ticketTypes,
                    Set<SeatCode> reservedSeats) {
        this(id, movieTitle, startsAt, null, 0, 0, price, ticketTypes, reservedSeats);
    }

    public Showtime(ShowtimeId id, String movieTitle, LocalDateTime startsAt, LocalDateTime endsAt, int totalSeats,
                    int availableSeats, Money price, List<TicketType> ticketTypes, Set<SeatCode> reservedSeats) {
        if (endsAt != null && startsAt != null && !endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("endsAt must be after startsAt");
        }
        if (totalSeats < 0 || availableSeats < 0 || availableSeats > totalSeats) {
            throw new IllegalArgumentException("seat counts");
        }
        this.endsAt = endsAt;
        this.totalSeats = totalSeats;
        this.availableSeats = availableSeats;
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

    /** Share of the room still AVAILABLE (0 when the room is unknown). */
    public double freeRatio() {
        return totalSeats == 0 ? 0 : (double) availableSeats / totalSeats;
    }

    /** True when every seat of the selection is RESERVED in the partner. */
    public boolean holds(SeatSelection seats) {
        return reservedSeats.containsAll(seats.seats());
    }
}
