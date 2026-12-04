package com.huntercodexs.archdemo.payment.gateway;

import com.huntercodexs.archdemo.payment.domain.*;
import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.Assert.*;

public class SimulatedPaymentGatewayTest {

    private SimulatedPaymentGateway gateway;

    @Before
    public void setUp() {
        gateway = new SimulatedPaymentGateway();
        gateway.clock = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
        gateway.defaultExpirationMinutes = 10;
    }

    private static Charge card(String token) {
        return new Charge(OrderId.of(1L), Money.of("10"), PaymentMethod.CREDIT_CARD, CardToken.of(token));
    }

    @Test
    public void pixIsPendingWithQrCodeAndDefaultExpiration() {
        GatewayResult result = gateway.createPix(new Charge(OrderId.of(1L), Money.of("10"), PaymentMethod.PIX, null));
        assertEquals(PaymentStatus.PENDING, result.getStatus());
        assertTrue(result.getTransactionId().startsWith("SIM-PIX-"));
        assertTrue(result.getPixQrCode().contains(result.getTransactionId()));
        assertEquals(LocalDateTime.of(2026, 12, 3, 12, 10), result.getExpiresAt());
    }

    @Test
    public void pixUsesTheRequestedExpiration() {
        LocalDateTime expiresAt = LocalDateTime.of(2026, 12, 3, 12, 7, 30);
        GatewayResult result = gateway.createPix(
                new Charge(OrderId.of(1L), Money.of("10"), PaymentMethod.PIX, null, expiresAt));
        assertEquals(expiresAt, result.getExpiresAt());
    }

    @Test
    public void ordinaryCardTokenIsApproved() {
        assertEquals(PaymentStatus.APPROVED, gateway.charge(card("tok_visa")).getStatus());
    }

    @Test
    public void declinedTokensAreRefusedWithReason() {
        GatewayResult declined = gateway.charge(card("tok_declined"));
        assertEquals(PaymentStatus.REFUSED, declined.getStatus());
        assertNull(declined.getTransactionId());
        assertTrue(gateway.charge(card("tok_insufficient_funds")).getRefusalReason().contains("insufficient"));
    }

    @Test
    public void refundsOnlyItsOwnTransactions() {
        assertTrue(gateway.refund("SIM-ABC").startsWith("SIM-RF-"));
        try {
            gateway.refund("OTHER-1");
            fail();
        } catch (IllegalStateException expected) {
            /*ok*/
        }
    }
}
