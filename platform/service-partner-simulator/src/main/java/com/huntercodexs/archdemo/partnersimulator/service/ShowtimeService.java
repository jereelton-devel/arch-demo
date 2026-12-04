package com.huntercodexs.archdemo.partnersimulator.service;

import com.huntercodexs.archdemo.partnersimulator.config.error.ApiError;
import com.huntercodexs.archdemo.partnersimulator.config.error.ApiException;
import com.huntercodexs.archdemo.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.archdemo.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.archdemo.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.archdemo.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.archdemo.partnersimulator.domain.ReservationStatus;
import com.huntercodexs.archdemo.partnersimulator.domain.SeatSelection;
import com.huntercodexs.archdemo.partnersimulator.domain.ShowtimeStatus;
import com.huntercodexs.archdemo.partnersimulator.dto.ShowtimeDetailDto;
import com.huntercodexs.archdemo.partnersimulator.dto.ShowtimeDto;
import com.huntercodexs.archdemo.partnersimulator.event.PartnerEvent;
import com.huntercodexs.archdemo.partnersimulator.event.PartnerEvents;
import com.huntercodexs.archdemo.partnersimulator.mapper.SimulatorMapper;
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
