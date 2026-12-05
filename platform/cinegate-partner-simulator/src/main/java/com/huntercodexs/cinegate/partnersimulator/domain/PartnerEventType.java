package com.huntercodexs.cinegate.partnersimulator.domain;

/**
 * Events the partner system sends to the platform (webhook through CINEGATE-ROUTER, signed with HMAC).
 */
public enum PartnerEventType {
    /** Hold time of a reservation is over; seats available again. */
    RESERVATION_EXPIRED,
    /** The partner released a reservation on its own side (e.g. box office). */
    RESERVATION_RELEASED,
    /** The showtime was canceled by the partner. */
    SHOWTIME_CANCELED,
    /** Seats changed outside the platform (e.g. sold at the box office). */
    SEATS_CHANGED
}
