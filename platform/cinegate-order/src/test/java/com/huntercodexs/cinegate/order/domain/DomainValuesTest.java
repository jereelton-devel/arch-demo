package com.huntercodexs.cinegate.order.domain;

import org.junit.Test;

import java.util.Arrays;

import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class DomainValuesTest {

    @Test
    public void moneyTimesQuantity() {
        assertEquals(Money.of("85.50"), Money.of("28.50").times(3));
    }

    @Test(expected = IllegalArgumentException.class)
    public void idsArePublicUuids() {
        /*spec 025: a sequential id is not accepted as a reference to another service*/
        UserId.of("7");
    }

    @Test(expected = IllegalArgumentException.class)
    public void showtimeIdRejectsPathCharacters() {
        ShowtimeId.of("1/../2");
    }

    @Test
    public void seatSelectionSize() {
        assertEquals(2, SeatSelection.of(Arrays.asList("A1", "A2")).size());
    }

    /*spec 026: the id of the charge comes from the partner and goes in paths; no path characters*/
    @Test
    public void chargeIdOfThePartner() {
        assertEquals("c-1", ChargeId.of("c-1").value());
        for (String invalid : new String[]{"", "c/1", "c 1", "../x"}) {
            try {
                ChargeId.of(invalid);
                org.junit.Assert.fail(invalid);
            } catch (IllegalArgumentException expected) {
                /*ok*/
            }
        }
    }

    /*spec 016 (R9): holder of the tickets e-mail, never the complete CPF*/
    @Test
    public void ticketHolder() {
        assertEquals("Maria S. (CPF ***.982.247-**)", TicketHolder.of(" Maria  da Silva Souza ", "***.982.247-**").toString());
        assertEquals("Maria", TicketHolder.of("Maria", null).toString());
        /*anything that is not a masked CPF is not shown*/
        assertEquals("Maria S.", TicketHolder.of("Maria Souza", "52998224725").toString());
        assertEquals("Maria S.", TicketHolder.of("Maria Souza", "529.982.247-25").toString());
        assertNull(TicketHolder.of(" ", "***.982.247-**"));
        assertNull(TicketHolder.of(null, null));
    }
}
