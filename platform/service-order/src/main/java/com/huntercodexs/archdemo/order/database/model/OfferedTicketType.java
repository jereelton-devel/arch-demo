package com.huntercodexs.archdemo.order.database.model;

import com.huntercodexs.archdemo.order.database.converter.MoneyConverter;
import com.huntercodexs.archdemo.order.database.converter.TicketTypeCodeConverter;
import com.huntercodexs.archdemo.order.domain.Money;
import com.huntercodexs.archdemo.order.domain.TicketType;
import com.huntercodexs.archdemo.order.domain.TicketTypeCode;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Convert;
import javax.persistence.Embeddable;

/**
 * Ticket type of the showtime copied into the order when it is created (table order_ticket_types): the prices the
 * customer saw are the prices charged.
 */
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Embeddable
public class OfferedTicketType {

    @Convert(converter = TicketTypeCodeConverter.class)
    @Column(name = "code", nullable = false, length = 30)
    private TicketTypeCode code;

    @Column(name = "label", nullable = false, length = 60)
    private String label;

    @Convert(converter = MoneyConverter.class)
    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private Money price;

    OfferedTicketType(TicketType type) {
        this.code = type.getCode();
        this.label = type.getLabel();
        this.price = type.getPrice();
    }
}
