package com.huntercodexs.cinegate.order.domain;

/**
 * Life cycle of an order (specs 003 and 026; the partner charges the ticket):
 * <pre>
 * RESERVED --confirm--> CONFIRMED --charge asked--> PAYMENT_PENDING --CHARGE_PAID--> PAID --refund--> REFUNDED
 * RESERVED | CONFIRMED | PAYMENT_PENDING --> CANCELED (see {@link CancelReason})
 * </pre>
 * The ticket types can be chosen again while RESERVED (no transition). PAID can only become REFUNDED.
 */
public enum OrderStatus {

    RESERVED, CONFIRMED, PAYMENT_PENDING, PAID, CANCELED, REFUNDED;

    public boolean canChangeTo(OrderStatus target) {
        switch (this) {
            case RESERVED:
                return target == CONFIRMED || target == CANCELED;
            case CONFIRMED:
                return target == PAYMENT_PENDING || target == CANCELED;
            case PAYMENT_PENDING:
                return target == PAID || target == CANCELED;
            case PAID:
                return target == REFUNDED;
            default:
                return false;
        }
    }

    /** The customer may cancel only before the charge is asked (a pending charge ends by the partner or expiration). */
    public boolean customerCanCancel() {
        return this == RESERVED || this == CONFIRMED;
    }

    /** Seats still held in the partner and waiting for the customer: subject to the reservation expiration. */
    public boolean isOpen() {
        return this == RESERVED || this == CONFIRMED || this == PAYMENT_PENDING;
    }
}
