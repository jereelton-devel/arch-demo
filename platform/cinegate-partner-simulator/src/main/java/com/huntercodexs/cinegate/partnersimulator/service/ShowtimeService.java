package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenants;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.MediaUrl;
import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationStatus;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import com.huntercodexs.cinegate.partnersimulator.domain.ShowtimeStatus;
import com.huntercodexs.cinegate.partnersimulator.dto.ShowtimeDetailDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ShowtimeDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import com.huntercodexs.cinegate.partnersimulator.mapper.SimulatorMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ShowtimeService {

    @Autowired
    ShowtimeRepository repository;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    PartnerEvents events;

    @Autowired
    Clock clock;

    @Autowired
    Tenants tenants;

    /** Showtimes of the cinema of the request (spec 036); all of them outside a request. */
    public List<ShowtimeDto> list() {
        String tenant = TenantContext.code();
        return (tenant == null ? repository.findAllByOrderByStartsAtAsc()
                : repository.findByTenantOrderByStartsAtAsc(tenant)).stream()
                .map(SimulatorMapper::toShowtime)
                .collect(Collectors.toList());
    }

    public ShowtimeDetailDto get(Long id) {
        return SimulatorMapper.toShowtimeDetail(find(id));
    }

    /** Sale made at the partner box office (outside the platform): the platform is notified (SEATS_CHANGED). */
    /** Demo controls (spec 022): a new showtime with a rectangular room and the default ticket types. */
    @Transactional
    public ShowtimeDetailDto create(String movieTitle, String room, LocalDateTime startsAt, int durationMinutes,
                                    Money price, RoomLayout layout) {
        return create(movieTitle, room, startsAt, durationMinutes, price, layout, null, null, null);
    }

    /** Spec 036: with the poster and the banner of the movie (null = none); belongs to the cinema of the request. */
    @Transactional
    public ShowtimeDetailDto create(String movieTitle, String room, LocalDateTime startsAt, int durationMinutes,
                                    Money price, RoomLayout layout, String posterUrl, String bannerUrl,
                                    MovieDetailsDto movie) {
        ShowtimeEntity showtime = ShowtimeEntity.create(movieTitle, room, startsAt, durationMinutes, price, layout)
                .belongsTo(tenants.currentCode());
        media(showtime, posterUrl, bannerUrl);
        movie(showtime, movie);
        return SimulatorMapper.toShowtimeDetail(repository.save(showtime));
    }

    /** Spec 036: changes the poster and the banner of a showtime (null or blank = none). */
    @Transactional
    public ShowtimeDetailDto updateMedia(Long id, String posterUrl, String bannerUrl) {
        ShowtimeEntity showtime = find(id);
        media(showtime, posterUrl, bannerUrl);
        return SimulatorMapper.toShowtimeDetail(showtime);
    }

    /** Spec 036, R14: changes the movie sheet of a showtime (null or empty = none). */
    @Transactional
    public ShowtimeDetailDto updateMovie(Long id, MovieDetailsDto movie) {
        ShowtimeEntity showtime = find(id);
        movie(showtime, movie);
        return SimulatorMapper.toShowtimeDetail(showtime);
    }

    private static void movie(ShowtimeEntity showtime, MovieDetailsDto movie) {
        try {
            showtime.movie(SimulatorMapper.toMovieDetails(movie));
        } catch (IllegalArgumentException e) {
            throw new ApiException(ApiError.INVALID_MOVIE_DETAILS);
        }
    }

    private static void media(ShowtimeEntity showtime, String posterUrl, String bannerUrl) {
        try {
            showtime.media(MediaUrl.ofNullable(posterUrl), MediaUrl.ofNullable(bannerUrl));
        } catch (IllegalArgumentException e) {
            throw new ApiException(ApiError.INVALID_MEDIA_URL);
        }
    }

    @Transactional
    public ShowtimeDetailDto sellAtBoxOffice(Long id, List<String> seatCodes) {
        SeatSelection seats = SeatSelection.of(seatCodes);
        ShowtimeEntity showtime = find(id);
        showtime.sellAtBoxOffice(seats);
        events.publishAfterCommit(PartnerEvent.seatsChanged(clock.instant(), showtime.getId(), seats.values()));
        return SimulatorMapper.toShowtimeDetail(showtime);
    }

    /**
     * Cancels the showtime: open reservations are released and the platform is notified (SHOWTIME_CANCELED), so it
     * cancels or refunds its orders. Repeating the call changes nothing and sends no new event.
     */
    @Transactional
    public ShowtimeDto cancel(Long id) {
        ShowtimeEntity showtime = find(id);
        if (showtime.getStatus() == ShowtimeStatus.CANCELED) {
            return SimulatorMapper.toShowtime(showtime);
        }
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);
        for (ReservationEntity reservation
                : reservationRepository.findByShowtime_IdAndStatus(id, ReservationStatus.RESERVED)) {
            reservation.release(now);
        }
        showtime.cancel();
        events.publishAfterCommit(PartnerEvent.showtimeCanceled(clock.instant(), showtime.getId()));
        return SimulatorMapper.toShowtime(showtime);
    }

    private ShowtimeEntity find(Long id) {
        return repository.findById(id).filter(showtime -> TenantContext.allows(showtime.getTenant()))
                .orElseThrow(() -> new ApiException(ApiError.SHOWTIME_NOT_FOUND));
    }
}
