package com.huntercodexs.cinegate.partnersimulator.database.model;

import com.huntercodexs.cinegate.partnersimulator.database.converter.MoneyConverter;
import com.huntercodexs.cinegate.partnersimulator.database.converter.TicketTypeCodeConverter;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.TicketTypeCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Convert;
import javax.persistence.Embeddable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

/**
 * Ticket type offered in a showtime, with its price (defined by the partner).
 */
@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TicketType {

    @Convert(converter = TicketTypeCodeConverter.class)
    @Column(name = "code", nullable = false, length = 30)
    private TicketTypeCode code;

    @Column(name = "label", nullable = false, length = 60)
    private String label;

    @Convert(converter = MoneyConverter.class)
    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private Money price;

    public TicketType(TicketTypeCode code, String label, Money price) {
        if (code == null || label == null || label.trim().isEmpty() || price == null) {
            throw new IllegalArgumentException("invalid ticket type");
        }
        this.code = code;
        this.label = label.trim();
        this.price = price;
    }

    /** Default table of the simulated partner: full price and half price (meia-entrada) for the benefits. */
    public static List<TicketType> defaults(Money fullPrice) {
        Money half = Money.of(fullPrice.amount().divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_EVEN));
        return Arrays.asList(
                new TicketType(TicketTypeCode.of("INTEIRA"), "Inteira", fullPrice),
                new TicketType(TicketTypeCode.of("MEIA_ESTUDANTE"), "Meia-entrada estudante", half),
                new TicketType(TicketTypeCode.of("MEIA_IDOSO"), "Meia-entrada idoso", half),
                new TicketType(TicketTypeCode.of("CRIANCA"), "Crianca", half),
                new TicketType(TicketTypeCode.of("PCD"), "Pessoa com deficiencia", half));
    }
}
