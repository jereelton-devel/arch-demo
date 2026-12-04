package com.huntercodexs.cinegate.payment.domain;

import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Answer of the acquirer: approved with a transaction id, refused with a reason, or (PIX) pending with the
 * transaction id, the QR code to pay and its expiration.
 */
@Getter
public final class GatewayResult {

    private final PaymentStatus status;
    private final String transactionId;
    private final String refusalReason;
    private final String pixQrCode;
    private final LocalDateTime expiresAt;

    private GatewayResult(PaymentStatus status, String transactionId, String refusalReason, String pixQrCode,
                          LocalDateTime expiresAt) {
        this.status = status;
        this.transactionId = transactionId;
        this.refusalReason = refusalReason;
        this.pixQrCode = pixQrCode;
        this.expiresAt = expiresAt;
    }

    public static GatewayResult approved(String transactionId) {
        requireTransaction(transactionId);
        return new GatewayResult(PaymentStatus.APPROVED, transactionId, null, null, null);
    }

    public static GatewayResult refused(String reason) {
        return new GatewayResult(PaymentStatus.REFUSED, null, reason, null, null);
    }

    public static GatewayResult pending(String transactionId, String pixQrCode, LocalDateTime expiresAt) {
        requireTransaction(transactionId);
        if (pixQrCode == null || pixQrCode.trim().isEmpty() || expiresAt == null) {
            throw new IllegalArgumentException("pixQrCode and expiresAt are required");
        }
        return new GatewayResult(PaymentStatus.PENDING, transactionId, null, pixQrCode, expiresAt);
    }

    public boolean isApproved() {
        return status == PaymentStatus.APPROVED;
    }

    private static void requireTransaction(String transactionId) {
        if (transactionId == null || transactionId.trim().isEmpty()) {
            throw new IllegalArgumentException("transactionId is required");
        }
    }
}
