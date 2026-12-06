package com.huntercodexs.cinegate.payment.database.model;

import com.huntercodexs.cinegate.payment.domain.PublicId;
import com.huntercodexs.cinegate.payment.config.error.ApiError;
import com.huntercodexs.cinegate.payment.config.error.ApiException;
import com.huntercodexs.cinegate.payment.database.converter.MoneyConverter;
import com.huntercodexs.cinegate.payment.database.converter.OrderIdConverter;
import com.huntercodexs.cinegate.payment.domain.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

/**
 * Payment attempt of an order. Card: final answer at once. PIX: PENDING until settled (APPROVED/REFUSED) or expired.
 * An APPROVED payment can be refunded. Transitions follow {@link PaymentStatus#canChangeTo}; {@link Version} makes
 * two concurrent transitions (e.g. settlement x expiration) fail instead of both succeeding.
 * The card token is not stored.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "payments")
@Table(name = "payments", indexes = {
        @Index(name = "idx_payments_order", columnList = "orderId"),
        @Index(name = "idx_payments_status", columnList = "status")},
        uniqueConstraints = @UniqueConstraint(name = "uk_payments_public_id", columnNames = "publicId"))
public class PaymentEntity {

    static final String PIX_NOT_PAID = "PIX not paid (simulated acquirer)";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*Spec 025: the only id that leaves this database*/
    @Column(nullable = false, length = 36, updatable = false)
    private String publicId = PublicId.newId();

    @Convert(converter = OrderIdConverter.class)
    @Column(nullable = false, length = 36)
    private OrderId orderId;

    @Convert(converter = MoneyConverter.class)
    @Column(nullable = false, precision = 10, scale = 2)
    private Money amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PaymentStatus status;

    @Column(length = 40)
    private String transactionId;

    @Column(length = 120)
    private String refusalReason;

    /*PIX only*/
    @Column(length = 200)
    private String pixQrCode;

    /*PIX only: after it the QR code can no longer be paid*/
    private LocalDateTime expiresAt;

    /*when the final answer arrived (card: creation; PIX: settlement or expiration)*/
    private LocalDateTime settledAt;

    @Column(length = 40)
    private String refundId;

    private LocalDateTime refundedAt;

    /*when CINEGATE-ORDER accepted the settlement notification (PIX)*/
    private LocalDateTime notifiedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Version
    @Column(nullable = false, columnDefinition = "bigint not null default 0")
    private long version;

    public static PaymentEntity of(Charge charge, GatewayResult result, LocalDateTime now) {
        PaymentEntity payment = new PaymentEntity();
        payment.orderId = charge.getOrderId();
        payment.amount = charge.getAmount();
        payment.method = charge.getMethod();
        payment.status = result.getStatus();
        payment.transactionId = result.getTransactionId();
        payment.refusalReason = result.getRefusalReason();
        payment.pixQrCode = result.getPixQrCode();
        payment.expiresAt = result.getExpiresAt();
        payment.settledAt = result.getStatus() == PaymentStatus.PENDING ? null : now;
        payment.createdAt = now;
        return payment;
    }

    public boolean isPendingPix() {
        return status == PaymentStatus.PENDING && method == PaymentMethod.PIX;
    }

    public boolean isDueToExpire(LocalDateTime now) {
        return isPendingPix() && expiresAt != null && !now.isBefore(expiresAt);
    }

    /** Acquirer settlement of a PIX: paid (APPROVED) or not (REFUSED). */
    public void settle(boolean paid, LocalDateTime now) {
        if (!isPendingPix()) {
            throw new ApiException(ApiError.NOT_PENDING);
        }
        changeTo(paid ? PaymentStatus.APPROVED : PaymentStatus.REFUSED, ApiError.NOT_PENDING);
        refusalReason = paid ? null : PIX_NOT_PAID;
        settledAt = now;
    }

    public void expire(LocalDateTime now) {
        if (!isPendingPix()) {
            throw new ApiException(ApiError.NOT_PENDING);
        }
        changeTo(PaymentStatus.EXPIRED, ApiError.NOT_PENDING);
        settledAt = now;
    }

    /** APPROVED -> REFUNDED; repeating it changes nothing (returns false). */
    public boolean refund(String refundId, LocalDateTime now) {
        if (status == PaymentStatus.REFUNDED) {
            return false;
        }
        changeTo(PaymentStatus.REFUNDED, ApiError.NOT_REFUNDABLE);
        this.refundId = refundId;
        refundedAt = now;
        return true;
    }

    public void notified(LocalDateTime now) {
        notifiedAt = now;
    }

    private void changeTo(PaymentStatus target, ApiError error) {
        if (!status.canChangeTo(target)) {
            throw new ApiException(error, error.getMessage() + " [" + status + " -> " + target + "]");
        }
        status = target;
    }
}
