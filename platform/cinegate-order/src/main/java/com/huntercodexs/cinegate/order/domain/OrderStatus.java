package com.huntercodexs.cinegate.order.domain;

/**
 * Life cycle of an order (spec 003):
 * <pre>
 * RESERVED --confirm--> CONFIRMED --card approved--> PAID --showtime canceled--> REFUNDED
 *                                 --PIX created---> PAYMENT_PENDING --PIX approved--> PAID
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
                return target == PAID || target == PAYMENT_PENDING || target == CANCELED;
            case PAYMENT_PENDING:
                return target == PAID || target == CANCELED;
            case PAID:
                return target == REFUNDED;
            default:
                return false;
        }
    }

    /** The customer may cancel only before paying (a pending PIX ends by settlement or expiration). */
    public boolean customerCanCancel() {
        return this == RESERVED || this == CONFIRMED;
    }

    /** Seats still held in the partner and waiting for the customer: subject to the reservation expiration. */
    public boolean isOpen() {
        return this == RESERVED || this == CONFIRMED || this == PAYMENT_PENDING;
    }
}
