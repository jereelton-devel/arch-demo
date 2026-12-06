package com.huntercodexs.cinegate.payment.database.model;

import com.huntercodexs.cinegate.payment.config.error.ApiException;
import com.huntercodexs.cinegate.payment.domain.*;
import org.junit.Test;

import java.time.LocalDateTime;

import static org.junit.Assert.*;

public class PaymentEntityTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);
    private static final LocalDateTime EXPIRES = NOW.plusMinutes(10);

    private static PaymentEntity pix() {
        return PaymentEntity.of(new Charge(OrderId.of(uuid(1)), Money.of("20"), PaymentMethod.PIX, null),
                GatewayResult.pending("SIM-PIX-1", "qr", EXPIRES), NOW);
    }

    private static PaymentEntity card() {
        return PaymentEntity.of(new Charge(OrderId.of(uuid(1)), Money.of("20"), PaymentMethod.CREDIT_CARD,
                CardToken.of("tok_visa")), GatewayResult.approved("SIM-1"), NOW);
    }

    @Test
    public void statusTransitions() {
        assertTrue(PaymentStatus.PENDING.canChangeTo(PaymentStatus.APPROVED));
        assertTrue(PaymentStatus.PENDING.canChangeTo(PaymentStatus.REFUSED));
        assertTrue(PaymentStatus.PENDING.canChangeTo(PaymentStatus.EXPIRED));
        assertTrue(PaymentStatus.APPROVED.canChangeTo(PaymentStatus.REFUNDED));
        assertFalse(PaymentStatus.PENDING.canChangeTo(PaymentStatus.REFUNDED));
        assertFalse(PaymentStatus.REFUSED.canChangeTo(PaymentStatus.APPROVED));
        assertFalse(PaymentStatus.EXPIRED.canChangeTo(PaymentStatus.APPROVED));
        assertFalse(PaymentStatus.REFUNDED.canChangeTo(PaymentStatus.APPROVED));
    }

    @Test
    public void pixIsPendingUntilSettled() {
        PaymentEntity payment = pix();
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        assertNull(payment.getSettledAt());
        assertEquals("qr", payment.getPixQrCode());

        payment.settle(true, NOW.plusSeconds(5));
        assertEquals(PaymentStatus.APPROVED, payment.getStatus());
        assertEquals(NOW.plusSeconds(5), payment.getSettledAt());
        assertError(6005, () -> payment.settle(false, NOW));
        assertError(6005, () -> payment.expire(EXPIRES));
    }

    @Test
    public void unpaidPixIsRefused() {
        PaymentEntity payment = pix();
        payment.settle(false, NOW);
        assertEquals(PaymentStatus.REFUSED, payment.getStatus());
        assertNotNull(payment.getRefusalReason());
    }

    @Test
    public void pixExpiresOnlyAtItsExpiration() {
        PaymentEntity payment = pix();
        assertFalse(payment.isDueToExpire(EXPIRES.minusSeconds(1)));
        assertTrue(payment.isDueToExpire(EXPIRES));
        payment.expire(EXPIRES);
        assertEquals(PaymentStatus.EXPIRED, payment.getStatus());
        assertFalse(payment.isDueToExpire(EXPIRES));
        assertError(6005, () -> payment.settle(true, EXPIRES));
    }

    @Test
    public void cardIsNeverPending() {
        PaymentEntity payment = card();
        assertEquals(NOW, payment.getSettledAt());
        assertError(6005, () -> payment.settle(true, NOW));
    }

    @Test
    public void refundIsIdempotentAndOnlyForApproved() {
        PaymentEntity payment = card();
        assertTrue(payment.refund("SIM-RF-1", NOW));
        assertFalse(payment.refund("SIM-RF-2", NOW));
        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        assertEquals("SIM-RF-1", payment.getRefundId());

        assertError(6004, () -> pix().refund("x", NOW));
    }

    static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
