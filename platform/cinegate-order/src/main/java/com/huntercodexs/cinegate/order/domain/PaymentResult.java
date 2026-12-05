package com.huntercodexs.cinegate.order.domain;

import lombok.Value;

import java.time.LocalDateTime;

/**
 * Answer of CINEGATE-PAYMENT for an order: APPROVED, REFUSED or (PIX) PENDING with the QR code to pay; a lookup
 * may also return EXPIRED (PIX not paid in time) or REFUNDED.
 */
@Value
public class PaymentResult {

    public enum Status { APPROVED, REFUSED, PENDING, EXPIRED, REFUNDED }

    PaymentId paymentId;
    Status status;
    String refusalReason;
    String pixQrCode;
    LocalDateTime pixExpiresAt;

    public static PaymentResult approved(PaymentId paymentId) {
        return new PaymentResult(paymentId, Status.APPROVED, null, null, null);
    }

    public static PaymentResult refused(PaymentId paymentId, String reason) {
        return new PaymentResult(paymentId, Status.REFUSED, reason, null, null);
    }

    public static PaymentResult pending(PaymentId paymentId, String pixQrCode, LocalDateTime pixExpiresAt) {
        return new PaymentResult(paymentId, Status.PENDING, null, pixQrCode, pixExpiresAt);
    }

    /** Current state of a payment (lookup or callback), without the PIX data. */
    public static PaymentResult of(PaymentId paymentId, Status status) {
        return new PaymentResult(paymentId, status, null, null, null);
    }

    public boolean isApproved() {
        return status == Status.APPROVED;
    }

    public boolean isPending() {
        return status == Status.PENDING;
    }
}
