package com.huntercodexs.cinegate.payment.domain;

import com.huntercodexs.cinegate.payment.config.error.ApiException;
import org.junit.Test;

import static org.junit.Assert.*;

public class ChargeTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    @Test
    public void pixDoesNotNeedNorKeepACardToken() {
        Charge charge = new Charge(OrderId.of(uuid(1)), Money.of("64.00"), PaymentMethod.PIX, CardToken.of("tok_visa"));
        assertNull(charge.getCardToken());
    }

    @Test
    public void creditCardNeedsACardToken() {
        try {
            new Charge(OrderId.of(uuid(1)), Money.of("64.00"), PaymentMethod.CREDIT_CARD, null);
            fail();
        } catch (ApiException e) {
            assertEquals(6003, e.getErrorCode());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroAmountIsRejected() {
        new Charge(OrderId.of(uuid(1)), Money.of("0"), PaymentMethod.PIX, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidCardTokenIsRejected() {
        CardToken.of("4111111111111111");
    }

    @Test
    public void cardTokenIsNotPrinted() {
        assertEquals("tok_***", CardToken.of("tok_visa").toString());
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidOrderIdIsRejected() {
        OrderId.of("0");
    }
}
