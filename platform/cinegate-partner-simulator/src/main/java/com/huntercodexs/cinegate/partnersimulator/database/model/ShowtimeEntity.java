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

    /*length of the showtime (spec 033): the end is told to the platform (sales close before it)*/
    @Column(nullable = false, columnDefinition = "int not null default 120")
    private int durationMinutes;

    /*Full price (INTEIRA); the price of each ticket type is in ticketTypes*/
    @Convert(converter = MoneyConverter.class)
    @Column(nullable = false, precision = 10, scale = 2)
    private Money price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, columnDefinition = "varchar(10) not null default 'SCHEDULED'")
    private ShowtimeStatus status;

    /*cinema of the showtime (spec 036): the X-Api-Key of the request tells which one; rows before it are CINE-DEMO*/
    @Column(nullable = false, length = 40, columnDefinition = "varchar(40) not null default 'CINE-DEMO'")
    private String tenant;

    /*media sent by the partner (spec 036): poster (portrait) and banner (landscape: image, animation or video)*/
    @Column(length = MediaUrl.MAX_LENGTH)
    private String posterUrl;

    @Column(length = MediaUrl.MAX_LENGTH)
    private String bannerUrl;

    /*movie sheet sent by the partner (spec 036, R14), every field optional; lists stored one item per line*/
    @Column(length = MovieDetails.ORIGINAL_TITLE_MAX)
    private String movieOriginalTitle;

    @Column(length = MovieDetails.SYNOPSIS_MAX)
    private String movieSynopsis;

    @Column(length = 2)
    private String movieAgeRating;

    @Column(length = 700)
    private String movieContentDescriptors;

    @Column(length = 250)
    private String movieGenres;

    @Column(length = MovieDetails.DIRECTOR_MAX)
    private String movieDirector;

    @Column(length = 1700)
    private String movieCast;

    @Column(length = MovieDetails.COUNTRY_MAX)
    private String movieCountry;

    private Integer movieReleaseYear;

    @Column(length = MovieDetails.DISTRIBUTOR_MAX)
    private String movieDistributor;

    @Column(length = MediaUrl.MAX_LENGTH)
    private String movieTrailerUrl;

    @OneToMany(mappedBy = "showtime", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<SeatEntity> seats = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "ticket_types", joinColumns = @JoinColumn(name = "showtimeId"))
    @OrderColumn(name = "position")
    private List<TicketType> ticketTypes = new ArrayList<>();

    public static final int DEFAULT_DURATION_MINUTES = 120;

    public static ShowtimeEntity create(String movieTitle, String room, LocalDateTime startsAt, Money price,
                                        RoomLayout layout) {
        return create(movieTitle, room, startsAt, DEFAULT_DURATION_MINUTES, price, layout);
    }

    public static ShowtimeEntity create(String movieTitle, String room, LocalDateTime startsAt, int durationMinutes,
                                        Money price, RoomLayout layout) {
        if (durationMinutes < 1) {
            throw new IllegalArgumentException("durationMinutes");
        }
        ShowtimeEntity showtime = new ShowtimeEntity();
        showtime.durationMinutes = durationMinutes;
        showtime.movieTitle = movieTitle;
        showtime.room = room;
        showtime.startsAt = startsAt;
        showtime.price = price;
        showtime.status = ShowtimeStatus.SCHEDULED;
        layout.seatCodes().forEach(code -> showtime.seats.add(new SeatEntity(showtime, code, layout.kindOf(code))));
        showtime.ticketTypes.addAll(TicketType.defaults(price));
        return showtime;
    }

    /** Spec 036: the cinema (tenant) the showtime belongs to; set once, when it is created. */
    public ShowtimeEntity belongsTo(String tenantCode) {
        if (tenantCode == null || tenantCode.isEmpty()) {
            throw new IllegalArgumentException("tenant");
        }
        this.tenant = tenantCode;
        return this;
    }

    /** Spec 036: poster and banner of the showtime (null = none). */
    public ShowtimeEntity media(MediaUrl poster, MediaUrl banner) {
        this.posterUrl = MediaUrl.valueOf(poster);
        this.bannerUrl = MediaUrl.valueOf(banner);
        return this;
    }

    /** Spec 036, R14: the movie sheet of the showtime (null or empty = none). */
    public ShowtimeEntity movie(MovieDetails movie) {
        MovieDetails details = movie == null ? MovieDetails.builder().build() : movie;
        this.movieOriginalTitle = details.getOriginalTitle();
        this.movieSynopsis = details.getSynopsis();
        this.movieAgeRating = details.getAgeRating();
        this.movieContentDescriptors = joinLines(details.getContentDescriptors());
        this.movieGenres = joinLines(details.getGenres());
        this.movieDirector = details.getDirector();
        this.movieCast = joinLines(details.getCast());
        this.movieCountry = details.getCountry();
        this.movieReleaseYear = details.getReleaseYear();
        this.movieDistributor = details.getDistributor();
        this.movieTrailerUrl = details.getTrailerUrl();
        return this;
    }

    /** The movie sheet, or null when the partner sent none. */
    public MovieDetails getMovie() {
        MovieDetails details = MovieDetails.builder()
                .originalTitle(movieOriginalTitle)
                .synopsis(movieSynopsis)
                .ageRating(movieAgeRating)
                .contentDescriptors(splitLines(movieContentDescriptors))
                .genres(splitLines(movieGenres))
                .director(movieDirector)
                .cast(splitLines(movieCast))
                .country(movieCountry)
                .releaseYear(movieReleaseYear)
                .distributor(movieDistributor)
                .trailerUrl(movieTrailerUrl)
                .build();
        return details.isEmpty() ? null : details;
    }

    private static String joinLines(List<String> items) {
        return items == null ? null : String.join("\n", items);
    }

    private static List<String> splitLines(String value) {
        return value == null || value.isEmpty() ? null : java.util.Arrays.asList(value.split("\n"));
    }

    public String getTenant() {
        return tenant == null || tenant.isEmpty() ? "CINE-DEMO" : tenant;
    }

    /** End of the showtime (spec 033); rows created before it have the default length. */
    public LocalDateTime getEndsAt() {
        return startsAt.plusMinutes(durationMinutes > 0 ? durationMinutes : DEFAULT_DURATION_MINUTES);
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
