package com.huntercodexs.archdemo.payment.domain;

import com.huntercodexs.archdemo.payment.config.error.ApiException;
import org.junit.Test;

import static org.junit.Assert.*;

public class ChargeTest {

    @Test
    public void pixDoesNotNeedNorKeepACardToken() {
        Charge charge = new Charge(OrderId.of(1L), Money.of("64.00"), PaymentMethod.PIX, CardToken.of("tok_visa"));
        assertNull(charge.getCardToken());
    }

    @Test
    public void creditCardNeedsACardToken() {
        try {
            new Charge(OrderId.of(1L), Money.of("64.00"), PaymentMethod.CREDIT_CARD, null);
            fail();
        } catch (ApiException e) {
            assertEquals(6003, e.getErrorCode());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroAmountIsRejected() {
        new Charge(OrderId.of(1L), Money.of("0"), PaymentMethod.PIX, null);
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
        OrderId.of(0L);
    }
}
