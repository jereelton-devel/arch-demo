package com.huntercodexs.cinegate.payment.domain;

/**
 * Card: the acquirer answers at once (APPROVED or REFUSED). PIX: PENDING until the acquirer settles it (APPROVED or
 * REFUSED) or its expiration (EXPIRED). An APPROVED payment can be refunded (REFUNDED).
 */
public enum PaymentStatus {

    PENDING, APPROVED, REFUSED, EXPIRED, REFUNDED;

    public boolean canChangeTo(PaymentStatus target) {
        switch (this) {
            case PENDING:
                return target == APPROVED || target == REFUSED || target == EXPIRED;
            case APPROVED:
                return target == REFUNDED;
            default:
                return false;
        }
    }

    /** Final answer of a PIX settlement or expiration: CINEGATE-ORDER is notified. */
    public boolean isSettlement() {
        return this == APPROVED || this == REFUSED || this == EXPIRED;
    }
}
