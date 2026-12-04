package com.huntercodexs.archdemo.order.domain;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class DomainValuesTest {

    @Test
    public void moneyTimesQuantity() {
        assertEquals(Money.of("85.50"), Money.of("28.50").times(3));
    }

    @Test(expected = IllegalArgumentException.class)
    public void idsArePositive() {
        UserId.of(0L);
    }

    @Test(expected = IllegalArgumentException.class)
    public void showtimeIdRejectsPathCharacters() {
        ShowtimeId.of("1/../2");
    }

    @Test
    public void seatSelectionSize() {
        assertEquals(2, SeatSelection.of(Arrays.asList("A1", "A2")).size());
    }
}
