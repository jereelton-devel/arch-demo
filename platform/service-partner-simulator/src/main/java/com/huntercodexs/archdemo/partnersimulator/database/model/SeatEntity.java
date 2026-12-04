package com.huntercodexs.archdemo.partnersimulator.database.model;

import com.huntercodexs.archdemo.partnersimulator.config.error.ApiError;
import com.huntercodexs.archdemo.partnersimulator.config.error.ApiException;
import com.huntercodexs.archdemo.partnersimulator.database.converter.SeatCodeConverter;
import com.huntercodexs.archdemo.partnersimulator.domain.SeatCode;
import com.huntercodexs.archdemo.partnersimulator.domain.SeatKind;
import com.huntercodexs.archdemo.partnersimulator.domain.SeatStatus;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;

/**
 * Seat of a showtime. {@link Version} makes two concurrent changes of the same seat (e.g. two reservations) fail
 * instead of both succeeding: the loser gets 409 (seat unavailable), never a double sale.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "seats")
@Table(name = "seats",
        uniqueConstraints = @UniqueConstraint(name = "uk_seats_showtime_code", columnNames = {"showtimeId", "code"}))
public class SeatEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "showtimeId", nullable = false)
    private ShowtimeEntity showtime;

    @Convert(converter = SeatCodeConverter.class)
    @Column(nullable = false, length = 3)
    private SeatCode code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SeatStatus status;

    /*nullable in the database: rows created before spec 003 are STANDARD*/
    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private SeatKind kind;

    @Version
    @Column(nullable = false, columnDefinition = "bigint not null default 0")
    private long version;

    SeatEntity(ShowtimeEntity showtime, SeatCode code, SeatKind kind) {
        this.showtime = showtime;
        this.code = code;
        this.status = SeatStatus.AVAILABLE;
        this.kind = kind;
    }

    public SeatKind getKind() {
        return kind == null ? SeatKind.STANDARD : kind;
    }

    void reserve() {
        changeTo(SeatStatus.RESERVED, ApiError.SEAT_UNAVAILABLE);
    }

    void sell() {
        changeTo(SeatStatus.SOLD, ApiError.INVALID_RESERVATION_STATE);
    }

    void release() {
        changeTo(SeatStatus.AVAILABLE, ApiError.INVALID_RESERVATION_STATE);
    }

    /** Sale made directly by the partner (box office): only an available seat. */
    void sellAtBoxOffice() {
        if (status != SeatStatus.AVAILABLE) {
            throw new ApiException(ApiError.SEAT_UNAVAILABLE, ApiError.SEAT_UNAVAILABLE.getMessage() + " [" + code + "]");
        }
        status = SeatStatus.SOLD;
    }

    private void changeTo(SeatStatus target, ApiError error) {
        if (!status.canChangeTo(target)) {
            throw new ApiException(error, error.getMessage() + " [" + code + "]");
        }
        status = target;
    }
}
