package com.huntercodexs.cinegate.order.domain;

/**
 * Events of a partner system that change orders (specs 003 and 026). SEATS_CHANGED (box office) only informs.
 */
public enum PartnerEventType {
    RESERVATION_EXPIRED, RESERVATION_RELEASED, SHOWTIME_CANCELED, SEATS_CHANGED,
    CHARGE_PAID, CHARGE_REFUSED, CHARGE_EXPIRED, CHARGE_REFUNDED, INVOICE_ISSUED,
    /*spec 018: the partner canceled the invoice of a refunded charge*/
    INVOICE_CANCELED
}
