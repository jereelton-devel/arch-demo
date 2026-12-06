package com.huntercodexs.cinegate.partnersimulator.domain;

/**
 * Charge of a reservation made by the partner (spec 026): PENDING -> PAID | REFUSED | EXPIRED, PAID -> REFUNDED and
 * EXPIRED -> PAID only for a late payment (the money arrives after the deadline; the seats are not sold).
 */
public enum ChargeStatus {

    PENDING, PAID, REFUSED, EXPIRED, REFUNDED;

    public boolean canChangeTo(ChargeStatus target) {
        switch (this) {
            case PENDING:
                return target == PAID || target == REFUSED || target == EXPIRED;
            case PAID:
                return target == REFUNDED;
            case EXPIRED:
                return target == PAID;
            default:
                return false;
        }
    }
}
