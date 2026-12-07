package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.cinegate.partnersimulator.demo.DemoSettings;
import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationCode;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationStatus;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationRequestDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import com.huntercodexs.cinegate.partnersimulator.mapper.SimulatorMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Reservations made by the platform. Any failure (seat unavailable, unknown seat) rolls back the whole reservation;
 * a concurrent change of the same seat fails at commit (optimistic lock, 409).
 */
@Service
@Transactional
public class ReservationService {

    @Autowired
    ShowtimeRepository showtimeRepository;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    PartnerEvents events;

    @Autowired
    Clock clock;

    @Autowired
    DemoSettings settings;

    @Autowired
    ChargeService charges;

    /**
     * With an Idempotency-Key, a retry (same key, showtime and seats) returns the reservation already created;
     * the same key with another showtime/seats is rejected (409).
     */
    public ReservationDto reserve(ReservationRequestDto request, String idempotencyKey) {
        SeatSelection seats = SeatSelection.of(request.getSeats());
        if (idempotencyKey != null) {
            Optional<ReservationEntity> existing = reservationRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent() && TenantContext.allows(existing.get().getShowtime().getTenant())) {
                if (!existing.get().sameRequest(request.getShowtimeId(), seats)) {
                    throw new ApiException(ApiError.IDEMPOTENCY_KEY_REUSED);
                }
                return SimulatorMapper.toReservation(existing.get());
            }
        }
        ShowtimeEntity showtime = showtimeRepository.findById(request.getShowtimeId())
                .filter(found -> TenantContext.allows(found.getTenant()))
                .orElseThrow(() -> new ApiException(ApiError.SHOWTIME_NOT_FOUND));
        LocalDateTime now = now();
        ReservationEntity reservation = ReservationEntity.reserve(showtime, seats, now, now.plus(settings.hold()),
                idempotencyKey);
        return SimulatorMapper.toReservation(reservationRepository.save(reservation));
    }

    public ReservationDto confirm(String code) {
        ReservationEntity reservation = find(code);
        reservation.confirm(now());
        return SimulatorMapper.toReservation(reservation);
    }

    public ReservationDto release(String code) {
        ReservationEntity reservation = find(code);
        reservation.release(now());
        return SimulatorMapper.toReservation(reservation);
    }

    /** Release decided by the partner itself (e.g. box office): the platform is notified. */
    public ReservationDto releaseAtBoxOffice(String code) {
        ReservationEntity reservation = find(code);
        boolean wasReserved = reservation.getStatus() == ReservationStatus.RESERVED;
        reservation.release(now());
        if (wasReserved) {
            events.publishAfterCommit(event(PartnerEventType.RESERVATION_RELEASED, reservation));
        }
        return SimulatorMapper.toReservation(reservation);
    }

    @Transactional(readOnly = true)
    public List<String> dueReservationCodes() {
        return reservationRepository.findByStatusAndExpiresAtLessThanEqual(ReservationStatus.RESERVED, now()).stream()
                .filter(reservation -> TenantContext.allows(reservation.getShowtime().getTenant()))
                .map(reservation -> reservation.getCode().value())
                .collect(Collectors.toList());
    }

    /**
     * Expires one reservation (own transaction) and notifies the platform: CHARGE_EXPIRED when it had a pending charge
     * (spec 026), otherwise RESERVATION_EXPIRED. Returns false if it was not due.
     */
    public boolean expire(String code) {
        ReservationEntity reservation = find(code);
        if (!reservation.expire(now())) {
            return false;
        }
        if (!charges.expireWith(reservation)) {
            events.publishAfterCommit(event(PartnerEventType.RESERVATION_EXPIRED, reservation));
        }
        return true;
    }

    private PartnerEvent event(PartnerEventType type, ReservationEntity reservation) {
        return PartnerEvent.reservation(type, clock.instant(), reservation.getShowtime().getId(),
                reservation.getCode().value(), reservation.getSeats().values());
    }

    private ReservationEntity find(String code) {
        return reservationRepository.findByCode(ReservationCode.of(code))
                .filter(reservation -> TenantContext.allows(reservation.getShowtime().getTenant()))
                .orElseThrow(() -> new ApiException(ApiError.RESERVATION_NOT_FOUND));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }
}
