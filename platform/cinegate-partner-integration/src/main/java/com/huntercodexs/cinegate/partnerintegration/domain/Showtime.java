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
    /*end of the showtime told by the partner (spec 033); null if the partner does not tell it*/
    LocalDateTime endsAt;
    Money price;
    List<TicketType> ticketTypes;
    List<Seat> seats;
    /*media sent by the partner (spec 036), sanitized: null = none*/
    String posterUrl;
    String bannerUrl;

    public Showtime(ShowtimeId id, String movieTitle, String room, LocalDateTime startsAt, Money price,
                    List<TicketType> ticketTypes, List<Seat> seats) {
        this(id, movieTitle, room, startsAt, null, price, ticketTypes, seats);
    }

    public Showtime(ShowtimeId id, String movieTitle, String room, LocalDateTime startsAt, LocalDateTime endsAt,
                    Money price, List<TicketType> ticketTypes, List<Seat> seats) {
        this(id, movieTitle, room, startsAt, endsAt, price, ticketTypes, seats, null, null);
    }

    /** Spec 036: with the poster and the banner told by the partner (invalid addresses are dropped). */
    public Showtime(ShowtimeId id, String movieTitle, String room, LocalDateTime startsAt, LocalDateTime endsAt,
                    Money price, List<TicketType> ticketTypes, List<Seat> seats, String posterUrl, String bannerUrl) {
        this.posterUrl = MediaUrl.sanitize(posterUrl);
        this.bannerUrl = MediaUrl.sanitize(bannerUrl);
        if (endsAt != null && startsAt != null && !endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("endsAt must be after startsAt");
        }
        this.id = id;
        this.endsAt = endsAt;
        this.movieTitle = movieTitle;
        this.room = room;
        this.startsAt = startsAt;
        this.price = price;
        this.ticketTypes = ticketTypes == null ? Collections.emptyList() : Collections.unmodifiableList(ticketTypes);
        this.seats = seats == null ? Collections.emptyList() : Collections.unmodifiableList(seats);
    }
}
