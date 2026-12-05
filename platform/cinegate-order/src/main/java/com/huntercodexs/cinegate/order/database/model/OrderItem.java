package com.huntercodexs.cinegate.order.database.model;

import com.huntercodexs.cinegate.order.database.converter.MoneyConverter;
import com.huntercodexs.cinegate.order.database.converter.SeatCodeConverter;
import com.huntercodexs.cinegate.order.database.converter.TicketTypeCodeConverter;
import com.huntercodexs.cinegate.order.domain.Money;
import com.huntercodexs.cinegate.order.domain.SeatCode;
import com.huntercodexs.cinegate.order.domain.TicketTypeCode;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Convert;
import javax.persistence.Embeddable;

/**
 * One seat of the order with the ticket type chosen and its price (table order_items).
 */
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Embeddable
public class OrderItem {

    @Convert(converter = SeatCodeConverter.class)
    @Column(name = "seat", nullable = false, length = 3)
    private SeatCode seat;

    @Convert(converter = TicketTypeCodeConverter.class)
    @Column(name = "ticketType", nullable = false, length = 30)
    private TicketTypeCode ticketType;

    @Convert(converter = MoneyConverter.class)
    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private Money price;

    OrderItem(SeatCode seat, TicketTypeCode ticketType, Money price) {
        this.seat = seat;
        this.ticketType = ticketType;
        this.price = price;
    }
}
