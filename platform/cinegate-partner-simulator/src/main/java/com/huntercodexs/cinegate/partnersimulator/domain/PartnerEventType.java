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
    SEATS_CHANGED,
    /** The customer paid the charge of a reservation; the seats are sold (spec 026). */
    CHARGE_PAID,
    /** The payment was refused in the partner checkout; the seats are released. */
    CHARGE_REFUSED,
    /** The charge expired with the reservation; the seats are released. */
    CHARGE_EXPIRED,
    /** The charge was refunded (asked by the platform). */
    CHARGE_REFUNDED,
    /** The partner issued the invoice of a paid charge (spec 026, D1). */
    INVOICE_ISSUED,
    /** The partner canceled the invoice of a refunded charge (spec 018, R4). */
    INVOICE_CANCELED
}
