package com.huntercodexs.archdemo.partnerintegration.domain;

import lombok.Value;

/**
 * Ticket type offered by the partner in a showtime, with its price (the partner defines types and prices).
 */
@Value
public class TicketType {

    TicketTypeCode code;
    String label;
    Money price;

    public TicketType(TicketTypeCode code, String label, Money price) {
        if (code == null || label == null || label.trim().isEmpty() || price == null) {
            throw new IllegalArgumentException("invalid ticket type");
        }
        this.code = code;
        this.label = label.trim();
        this.price = price;
    }
}
