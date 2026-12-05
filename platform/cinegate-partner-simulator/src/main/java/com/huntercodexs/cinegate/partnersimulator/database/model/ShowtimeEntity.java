package com.huntercodexs.cinegate.partnersimulator.database.model;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.database.converter.MoneyConverter;
import com.huntercodexs.cinegate.partnersimulator.domain.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A movie session in a room, with its seat map and ticket types. Seats change through reservations or box office
 * sales; a canceled showtime accepts neither.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "showtimes")
@Table(name = "showtimes")
public class ShowtimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String movieTitle;

    @Column(nullable = false, length = 40)
    private String room;

    @Column(nullable = false)
    private LocalDateTime startsAt;

    /*Full price (INTEIRA); the price of each ticket type is in ticketTypes*/
    @Convert(converter = MoneyConverter.class)
    @Column(nullable = false, precision = 10, scale = 2)
    private Money price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, columnDefinition = "varchar(10) not null default 'SCHEDULED'")
    private ShowtimeStatus status;

    @OneToMany(mappedBy = "showtime", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<SeatEntity> seats = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "ticket_types", joinColumns = @JoinColumn(name = "showtimeId"))
    @OrderColumn(name = "position")
    private List<TicketType> ticketTypes = new ArrayList<>();

    public static ShowtimeEntity create(String movieTitle, String room, LocalDateTime startsAt, Money price,
                                        RoomLayout layout) {
        ShowtimeEntity showtime = new ShowtimeEntity();
        showtime.movieTitle = movieTitle;
        showtime.room = room;
        showtime.startsAt = startsAt;
        showtime.price = price;
        showtime.status = ShowtimeStatus.SCHEDULED;
        layout.seatCodes().forEach(code -> showtime.seats.add(new SeatEntity(showtime, code, layout.kindOf(code))));
        showtime.ticketTypes.addAll(TicketType.defaults(price));
        return showtime;
    }

    public List<SeatEntity> getSeats() {
        return Collections.unmodifiableList(seats);
    }

    public List<TicketType> getTicketTypes() {
        return Collections.unmodifiableList(ticketTypes);
    }

    public ShowtimeStatus getStatus() {
        return status == null ? ShowtimeStatus.SCHEDULED : status;
    }

    /** Showtimes created before spec 003 have no ticket types: the default table is added. */
    public boolean ensureTicketTypes() {
        if (!ticketTypes.isEmpty()) {
            return false;
        }
        ticketTypes.addAll(TicketType.defaults(price));
        return true;
    }

    public void cancel() {
        if (getStatus() == ShowtimeStatus.CANCELED) {
            return;
        }
        status = ShowtimeStatus.CANCELED;
    }

    public void sellAtBoxOffice(SeatSelection selection) {
        ensureScheduled();
        selection.seats().forEach(code -> seat(code).sellAtBoxOffice());
    }

    void reserve(SeatSelection selection) {
        ensureScheduled();
        selection.seats().forEach(code -> seat(code).reserve());
    }

    void sell(SeatSelection selection) {
        selection.seats().forEach(code -> seat(code).sell());
    }

    void release(SeatSelection selection) {
        selection.seats().forEach(code -> seat(code).release());
    }

    private void ensureScheduled() {
        if (getStatus() == ShowtimeStatus.CANCELED) {
            throw new ApiException(ApiError.SHOWTIME_CANCELED);
        }
    }

    private SeatEntity seat(SeatCode code) {
        return seats.stream()
                .filter(seat -> seat.getCode().equals(code))
                .findFirst()
                .orElseThrow(() -> new ApiException(ApiError.SEAT_NOT_FOUND,
                        ApiError.SEAT_NOT_FOUND.getMessage() + " [" + code + "]"));
    }
}
