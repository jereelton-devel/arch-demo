package com.huntercodexs.cinegate.order.domain;

import lombok.Value;

import java.time.LocalDateTime;

/**
 * Seats held in the partner system for an order, until {@code expiresAt} (UTC; null when the partner does not tell).
 */
@Value
public class Reservation {
    ReservationCode code;
    SeatSelection seats;
    LocalDateTime expiresAt;
}
