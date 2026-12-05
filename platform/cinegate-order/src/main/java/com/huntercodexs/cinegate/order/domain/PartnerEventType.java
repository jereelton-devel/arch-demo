package com.huntercodexs.cinegate.order.domain;

/**
 * Events of a partner system that change orders (spec 003). SEATS_CHANGED (box office) only informs.
 */
public enum PartnerEventType {
    RESERVATION_EXPIRED, RESERVATION_RELEASED, SHOWTIME_CANCELED, SEATS_CHANGED
}
