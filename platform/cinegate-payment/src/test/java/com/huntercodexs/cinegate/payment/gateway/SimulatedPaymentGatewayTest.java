package com.huntercodexs.cinegate.payment.gateway;

import com.huntercodexs.cinegate.payment.domain.*;
import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.Assert.*;

public class SimulatedPaymentGatewayTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private SimulatedPaymentGateway gateway;

    @Before
    public void setUp() {
        gateway = new SimulatedPaymentGateway();
        gateway.clock = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
        gateway.defaultExpirationMinutes = 10;
    }

    private static Charge card(String token) {
        return new Charge(OrderId.of(uuid(1)), Money.of("10"), PaymentMethod.CREDIT_CARD, CardToken.of(token));
    }

    @Test
    public void pixIsPendingWithQrCodeAndDefaultExpiration() {
        GatewayResult result = gateway.createPix(new Charge(OrderId.of(uuid(1)), Money.of("10"), PaymentMethod.PIX, null));
        assertEquals(PaymentStatus.PENDING, result.getStatus());
        assertTrue(result.getTransactionId().startsWith("SIM-PIX-"));
        assertTrue(result.getPixQrCode().contains(result.getTransactionId()));
        assertEquals(LocalDateTime.of(2026, 12, 3, 12, 10), result.getExpiresAt());
    }

    @Test
    public void pixUsesTheRequestedExpiration() {
        LocalDateTime expiresAt = LocalDateTime.of(2026, 12, 3, 12, 7, 30);
        GatewayResult result = gateway.createPix(
                new Charge(OrderId.of(uuid(1)), Money.of("10"), PaymentMethod.PIX, null, expiresAt));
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
