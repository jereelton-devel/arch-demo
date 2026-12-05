package com.huntercodexs.cinegate.order.domain;

/**
 * Why an order was canceled: by the customer, payment refused, reservation expired, released or showtime canceled
 * by the partner, or the reservation was lost after the payment (refunded).
 */
public enum CancelReason {
    CUSTOMER, PAYMENT_REFUSED, EXPIRED, PARTNER_RELEASED, SHOWTIME_CANCELED, RESERVATION_LOST
}
