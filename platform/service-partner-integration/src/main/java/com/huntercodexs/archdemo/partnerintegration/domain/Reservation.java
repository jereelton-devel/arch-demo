package com.huntercodexs.archdemo.partnerintegration.domain;

import lombok.Value;

import java.time.LocalDateTime;

/**
 * Reservation in the platform contract. {@code expiresAt} (UTC) is the end of the partner hold time, the source of
 * truth for the platform; null when the partner does not tell it.
 */
@Value
public class Reservation {
    ReservationCode code;
    ShowtimeId showtimeId;
    SeatSelection seats;
    ReservationStatus status;
    LocalDateTime expiresAt;
}
