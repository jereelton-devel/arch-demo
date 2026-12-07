package com.huntercodexs.cinegate.partnerintegration.domain;

/**
 * Events a partner system sends to the platform (webhook through CINEGATE-ROUTER, signed with HMAC; spec 003).
 */
public enum PartnerEventType {
    /** Hold time of a reservation is over; seats available again. Requires reservationCode. */
    RESERVATION_EXPIRED(true, false, false),
    /** The partner released a reservation on its own side. Requires reservationCode. */
    RESERVATION_RELEASED(true, false, false),
    /** The showtime was canceled by the partner. */
    SHOWTIME_CANCELED(false, false, false),
    /** Seats changed outside the platform (e.g. box office). Requires seats. */
    SEATS_CHANGED(false, true, false),
    /** Spec 026: the customer paid the charge (seats sold). Requires reservationCode and the charge data. */
    CHARGE_PAID(true, false, true),
    /** Spec 026: payment refused in the partner checkout (seats released). */
    CHARGE_REFUSED(true, false, true),
    /** Spec 026: the charge expired with the reservation (seats released). */
    CHARGE_EXPIRED(true, false, true),
    /** Spec 026: the charge was refunded. */
    CHARGE_REFUNDED(true, false, true),
    /** Spec 026: the partner issued the invoice of a paid charge. Requires charge.invoiceNumber. */
    INVOICE_ISSUED(true, false, true),
    /** Spec 018: the partner canceled the invoice of a refunded charge. Requires charge.invoiceNumber. */
    INVOICE_CANCELED(true, false, true);

    private final boolean requiresReservation;
    private final boolean requiresSeats;
    private final boolean requiresCharge;

    PartnerEventType(boolean requiresReservation, boolean requiresSeats, boolean requiresCharge) {
        this.requiresReservation = requiresReservation;
        this.requiresSeats = requiresSeats;
        this.requiresCharge = requiresCharge;
    }

    public boolean requiresReservation() {
        return requiresReservation;
    }

    public boolean requiresSeats() {
        return requiresSeats;
    }

    public boolean requiresCharge() {
        return requiresCharge;
    }
}
