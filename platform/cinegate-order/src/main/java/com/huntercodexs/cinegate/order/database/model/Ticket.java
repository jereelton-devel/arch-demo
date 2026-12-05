package com.huntercodexs.cinegate.order.database.model;

import com.huntercodexs.cinegate.order.database.converter.SeatCodeConverter;
import com.huntercodexs.cinegate.order.database.converter.TicketCodeConverter;
import com.huntercodexs.cinegate.order.domain.SeatCode;
import com.huntercodexs.cinegate.order.domain.TicketCode;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Convert;
import javax.persistence.Embeddable;

/**
 * Ticket of one seat of a paid order (table order_tickets).
 */
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Embeddable
public class Ticket {

    @Convert(converter = SeatCodeConverter.class)
    @Column(name = "seat", nullable = false, length = 3)
    private SeatCode seat;

    @Convert(converter = TicketCodeConverter.class)
    @Column(name = "code", nullable = false, length = 14, unique = true)
    private TicketCode code;

    Ticket(SeatCode seat, TicketCode code) {
        this.seat = seat;
        this.code = code;
    }
}
