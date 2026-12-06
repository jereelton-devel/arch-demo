package com.huntercodexs.cinegate.partnersimulator.database.model;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.database.converter.ReservationCodeConverter;
import com.huntercodexs.cinegate.partnersimulator.database.converter.SeatSelectionConverter;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationCode;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationStatus;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.HashSet;

/**
 * Seats held for the platform until {@link #expiresAt}. Confirming sells them; releasing or expiring makes them
 * available again. confirm/release are idempotent: repeating a call that already happened changes nothing.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "reservations")
@Table(name = "reservations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_reservations_code", columnNames = "code"),
        @UniqueConstraint(name = "uk_reservations_idempotency_key", columnNames = "idempotencyKey")})
public class ReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = ReservationCodeConverter.class)
    @Column(nullable = false, length = 64)
    private ReservationCode code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "showtimeId", nullable = false)
    private ShowtimeEntity showtime;

    @Convert(converter = SeatSelectionConverter.class)
    @Column(nullable = false, length = 60)
    private SeatSelection seats;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ReservationStatus status;

    /*Key sent by the platform (Idempotency-Key): a retried reservation returns the same one*/
    @Column(length = 64)
    private String idempotencyKey;

    /*nullable in the database: reservations created before spec 003 never expire*/
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static ReservationEntity reserve(ShowtimeEntity showtime, SeatSelection seats, LocalDateTime now,
                                            LocalDateTime expiresAt, String idempotencyKey) {
        if (expiresAt == null || !expiresAt.isAfter(now)) {
            throw new IllegalArgumentException("expiresAt must be after now");
        }
        showtime.reserve(seats);
        ReservationEntity reservation = new ReservationEntity();
        reservation.code = ReservationCode.generate();
        reservation.showtime = showtime;
        reservation.seats = seats;
        reservation.status = ReservationStatus.RESERVED;
        reservation.idempotencyKey = idempotencyKey;
        reservation.expiresAt = expiresAt;
        reservation.createdAt = now;
        reservation.updatedAt = now;
        return reservation;
    }

    /** Same showtime and seats (in any order): a retry of the reservation that created this one. */
    public boolean sameRequest(Long showtimeId, SeatSelection selection) {
        return showtime.getId() != null && showtime.getId().equals(showtimeId)
                && new HashSet<>(seats.seats()).equals(new HashSet<>(selection.seats()));
    }

    public boolean isDue(LocalDateTime now) {
        return status == ReservationStatus.RESERVED && expiresAt != null && !now.isBefore(expiresAt);
    }

    /** Seats still held for the platform (RESERVED and within the hold time). */
    public boolean isHeld(LocalDateTime now) {
        return status == ReservationStatus.RESERVED && (expiresAt == null || now.isBefore(expiresAt));
    }

    public void confirm(LocalDateTime now) {
        if (status == ReservationStatus.CONFIRMED) {
            return;
        }
        if (status == ReservationStatus.EXPIRED || isDue(now)) {
            /*a due reservation is expired by the job (and the platform notified); it can no longer be sold*/
            throw new ApiException(ApiError.RESERVATION_EXPIRED);
        }
        changeTo(ReservationStatus.CONFIRMED, now);
        showtime.sell(seats);
    }

    public void release(LocalDateTime now) {
        if (status.isReleased()) {
            return;
        }
        changeTo(ReservationStatus.RELEASED, now);
        showtime.release(seats);
    }

    /** Expires the reservation when its hold time is over. Returns false when there was nothing to do. */
    public boolean expire(LocalDateTime now) {
        if (!isDue(now)) {
            return false;
        }
        changeTo(ReservationStatus.EXPIRED, now);
        showtime.release(seats);
        return true;
    }

    private void changeTo(ReservationStatus target, LocalDateTime now) {
        if (!status.canChangeTo(target)) {
            throw new ApiException(ApiError.INVALID_RESERVATION_STATE,
                    ApiError.INVALID_RESERVATION_STATE.getMessage() + " [" + status + " -> " + target + "]");
        }
        status = target;
        updatedAt = now;
    }
}
