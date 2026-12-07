package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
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

    public List<ShowtimeDto> list() {
        return repository.findAllByOrderByStartsAtAsc().stream()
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
        ShowtimeEntity showtime = repository.save(ShowtimeEntity.create(movieTitle, room, startsAt, durationMinutes,
                price, layout));
        return SimulatorMapper.toShowtimeDetail(showtime);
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
        return repository.findById(id).orElseThrow(() -> new ApiException(ApiError.SHOWTIME_NOT_FOUND));
    }
}
