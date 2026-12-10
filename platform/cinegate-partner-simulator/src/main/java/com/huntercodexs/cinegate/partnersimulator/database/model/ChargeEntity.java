package com.huntercodexs.cinegate.partnersimulator.database.model;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.database.converter.MoneyConverter;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Charge of one reservation (spec 026): the platform asks, the customer pays in the partner environment (checkout or
 * PIX of the partner), and paying confirms the seats. One charge per reservation; it expires with the reservation.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "charges")
@Table(name = "charges", uniqueConstraints = {
        @UniqueConstraint(name = "uk_charges_charge_id", columnNames = "chargeId"),
        @UniqueConstraint(name = "uk_charges_reservation", columnNames = "reservationId")})
public class ChargeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String chargeId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservationId", nullable = false)
    private ReservationEntity reservation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ChargeMethod method;

    @Convert(converter = MoneyConverter.class)
    @Column(nullable = false, precision = 10, scale = 2)
    private Money amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ChargeStatus status;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(length = 64)
    private String transactionId;

    /*DEBIT_CARD (spec 043): BIN of the bank that authorized the debit, asked again for the refund*/
    @Column(length = 6)
    private String cardIssuer;

    private LocalDateTime paidAt;

    private LocalDateTime refundedAt;

    @Column(length = 30)
    private String invoiceNumber;

    /*the partner cancels its invoice when the charge is refunded (spec 018, R4)*/
    private LocalDateTime invoiceCanceledAt;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    /** The charge expires with the reservation (or earlier, when the platform asks a shorter deadline). */
    public static ChargeEntity request(ReservationEntity reservation, ChargeMethod method, Money amount,
                                       LocalDateTime requestedExpiresAt, LocalDateTime now) {
        if (!reservation.isHeld(now)) {
            throw new ApiException(ApiError.CHARGE_NOT_ALLOWED);
        }
        if (amount.amount().signum() <= 0) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [amount]");
        }
        ChargeEntity charge = new ChargeEntity();
        charge.chargeId = UUID.randomUUID().toString();
        charge.reservation = reservation;
        charge.method = method;
        charge.amount = amount;
        charge.status = ChargeStatus.PENDING;
        LocalDateTime holdEnd = reservation.getExpiresAt();
        charge.expiresAt = requestedExpiresAt != null && holdEnd != null && requestedExpiresAt.isBefore(holdEnd)
                ? requestedExpiresAt.withNano(0) : holdEnd;
        if (charge.expiresAt == null) {
            throw new ApiException(ApiError.CHARGE_NOT_ALLOWED);
        }
        charge.createdAt = now;
        charge.updatedAt = now;
        return charge;
    }

    public boolean isPending() {
        return status == ChargeStatus.PENDING;
    }

    public boolean isDue(LocalDateTime now) {
        return isPending() && !now.isBefore(expiresAt);
    }

    /**
     * The customer paid in the partner environment. Normally the seats are sold at the same time (atomic on the
     * partner side). A late payment (lateAllowed, demo) is approved without selling the seats: the platform asks the
     * refund (spec 026, D3).
     */
    public void pay(String transactionId, LocalDateTime now, boolean lateAllowed) {
        boolean expired = status == ChargeStatus.EXPIRED;
        if (!expired) {
            ensurePending();
        }
        boolean late = expired || isDue(now) || !reservation.isHeld(now);
        if (late && !lateAllowed) {
            throw new ApiException(ApiError.CHARGE_EXPIRED);
        }
        if (!late) {
            reservation.confirm(now);
        }
        changeTo(ChargeStatus.PAID, now);
        this.transactionId = transactionId;
        this.paidAt = now;
    }

    /** Debit authorized by the bank of the card (spec 043): kept to ask that bank for the refund. */
    public void authorizedBy(String issuerBin) {
        this.cardIssuer = issuerBin;
    }

    /** Payment refused in the partner checkout: the seats are released. */
    public void refuse(LocalDateTime now) {
        ensurePending();
        changeTo(ChargeStatus.REFUSED, now);
        reservation.release(now);
    }

    /** Expired with the reservation (the reservation itself is expired by the caller). */
    public boolean expire(LocalDateTime now) {
        if (!isPending()) {
            return false;
        }
        changeTo(ChargeStatus.EXPIRED, now);
        return true;
    }

    /** Refund asked by the platform. Idempotent: an already refunded charge changes nothing (returns false). */
    public boolean refund(LocalDateTime now) {
        if (status == ChargeStatus.REFUNDED) {
            return false;
        }
        if (status != ChargeStatus.PAID) {
            throw new ApiException(ApiError.CHARGE_NOT_REFUNDABLE,
                    ApiError.CHARGE_NOT_REFUNDABLE.getMessage() + " [" + status + "]");
        }
        changeTo(ChargeStatus.REFUNDED, now);
        refundedAt = now;
        cancelInvoice(now);
        return true;
    }

    /**
     * Cancels the invoice of a refunded charge (spec 018, R4). Only once; returns whether it changed (false without
     * invoice, already canceled or not refunded).
     */
    public boolean cancelInvoice(LocalDateTime now) {
        if (invoiceNumber == null || invoiceCanceledAt != null || status != ChargeStatus.REFUNDED) {
            return false;
        }
        invoiceCanceledAt = now;
        updatedAt = now;
        return true;
    }

    /** Invoice issued by the partner (spec 026, D1). Only once, only for a paid charge. */
    public boolean issueInvoice(String number, LocalDateTime now) {
        if (invoiceNumber != null) {
            return false;
        }
        if (status != ChargeStatus.PAID && status != ChargeStatus.REFUNDED) {
            throw new ApiException(ApiError.CHARGE_NOT_PAID);
        }
        invoiceNumber = number;
        updatedAt = now;
        /*an invoice issued for an already refunded charge is born canceled (spec 018, R4)*/
        cancelInvoice(now);
        return true;
    }

    private void ensurePending() {
        if (!isPending()) {
            throw new ApiException(ApiError.CHARGE_NOT_PENDING,
                    ApiError.CHARGE_NOT_PENDING.getMessage() + " [" + status + "]");
        }
    }

    private void changeTo(ChargeStatus target, LocalDateTime now) {
        if (!status.canChangeTo(target)) {
            throw new ApiException(ApiError.CHARGE_NOT_PENDING,
                    ApiError.CHARGE_NOT_PENDING.getMessage() + " [" + status + " -> " + target + "]");
        }
        status = target;
        updatedAt = now;
    }
}
