package com.huntercodexs.archdemo.partnerintegration.domain;

/**
 * Reservation status in the platform contract (each connector translates the partner status to it).
 * EXPIRED: the partner hold time is over and the seats are available again.
 */
public enum ReservationStatus {
    RESERVED, CONFIRMED, RELEASED, EXPIRED
}
