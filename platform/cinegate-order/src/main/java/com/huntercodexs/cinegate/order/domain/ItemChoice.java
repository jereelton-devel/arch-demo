package com.huntercodexs.cinegate.order.domain;

import lombok.Value;

/**
 * Ticket type chosen by the customer for one seat of the order.
 */
@Value
public class ItemChoice {
    SeatCode seat;
    TicketTypeCode ticketType;
}
