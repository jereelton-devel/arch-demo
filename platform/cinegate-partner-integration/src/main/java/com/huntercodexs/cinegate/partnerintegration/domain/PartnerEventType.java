package com.huntercodexs.cinegate.partnerintegration.domain;

/**
 * Events a partner system sends to the platform (webhook through CINEGATE-ROUTER, signed with HMAC; spec 003).
 */
public enum PartnerEventType {
    /** Hold time of a reservation is over; seats available again. Requires reservationCode. */
    RESERVATION_EXPIRED(true, false),
    /** The partner released a reservation on its own side. Requires reservationCode. */
    RESERVATION_RELEASED(true, false),
    /** The showtime was canceled by the partner. */
    SHOWTIME_CANCELED(false, false),
    /** Seats changed outside the platform (e.g. box office). Requires seats. */
    SEATS_CHANGED(false, true);

    private final boolean requiresReservation;
    private final boolean requiresSeats;

    PartnerEventType(boolean requiresReservation, boolean requiresSeats) {
        this.requiresReservation = requiresReservation;
        this.requiresSeats = requiresSeats;
    }

    public boolean requiresReservation() {
        return requiresReservation;
    }

    public boolean requiresSeats() {
        return requiresSeats;
    }
}
