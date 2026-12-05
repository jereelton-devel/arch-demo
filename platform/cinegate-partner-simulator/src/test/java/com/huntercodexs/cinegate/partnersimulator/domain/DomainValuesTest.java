package com.huntercodexs.cinegate.partnersimulator.domain;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class DomainValuesTest {

    @Test
    public void moneyKeepsTwoDecimals() {
        assertEquals(new BigDecimal("32.00"), Money.of("32").amount());
        assertEquals(Money.of("28.5"), Money.of(new BigDecimal("28.50")));
    }

    @Test(expected = IllegalArgumentException.class)
    public void moneyIsNeverNegative() {
        Money.of("-1");
    }

    @Test
    public void seatCodeIsNormalized() {
        SeatCode seat = SeatCode.of(" f7 ");
        assertEquals('F', seat.row());
        assertEquals(7, seat.number());
        assertEquals("F7", seat.value());
    }

    @Test(expected = IllegalArgumentException.class)
    public void seatCodeRejectsInvalidFormat() {
        SeatCode.of("7F");
    }

    @Test
    public void seatSelectionRoundTripsAsText() {
        SeatSelection selection = SeatSelection.of(Arrays.asList("F7", "f8"));
        assertEquals("F7,F8", selection.asText());
        assertEquals(selection, SeatSelection.parse("F7,F8"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void seatSelectionRejectsRepeatedSeats() {
        SeatSelection.of(Arrays.asList("F7", "f7"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void seatSelectionRejectsEmptySelection() {
        SeatSelection.of(Arrays.asList());
    }

    @Test
    public void roomLayoutGeneratesRowsAndNumbers() {
        assertEquals(Arrays.asList(SeatCode.of("A1"), SeatCode.of("A2"), SeatCode.of("B1"), SeatCode.of("B2")),
                RoomLayout.of(2, 2).seatCodes());
    }
}
