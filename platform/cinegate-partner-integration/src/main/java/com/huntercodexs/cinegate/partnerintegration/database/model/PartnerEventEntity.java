package com.huntercodexs.cinegate.partnerintegration.database.model;

import com.huntercodexs.cinegate.partnerintegration.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnerintegration.domain.Money;
import java.math.BigDecimal;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Event received from a partner (already authenticated). eventId is unique per partner: a repeated delivery is
 * recognized and not processed again. The event is then forwarded to CINEGATE-ORDER (status PENDING -> FORWARDED,
 * or FAILED after the maximum attempts).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity(name = "partner_events")
@Table(name = "partner_events", uniqueConstraints = @UniqueConstraint(name = "uk_partner_events_partner_event",
        columnNames = {"partnerId", "eventId"}),
        indexes = @Index(name = "idx_partner_events_status", columnList = "status"))
public class PartnerEventEntity {

    private static final String SEPARATOR = ",";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long partnerId;

    @Column(nullable = false, length = 64)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PartnerEventType type;

    @Column(nullable = false, length = 40)
    private String showtimeId;

    @Column(length = 64)
    private String reservationCode;

    @Column(length = 60)
    private String seats;

    /*CHARGE_* and INVOICE_ISSUED (spec 026): charge data, never personal data of the payer*/
    @Column(length = 64)
    private String chargeId;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private ChargeMethod chargeMethod;

    @Column(precision = 10, scale = 2)
    private BigDecimal chargeAmount;

    @Column(length = 64)
    private String transactionId;

    private LocalDateTime paidAt;

    @Column(length = 30)
    private String invoiceNumber;

    @Column(nullable = false)
    private LocalDateTime occurredAt;

    @Column(nullable = false)
    private LocalDateTime receivedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PartnerEventStatus status;

    @Column(nullable = false)
    private int forwardAttempts;

    private LocalDateTime forwardedAt;

    public static PartnerEventEntity receive(Long partnerId, String eventId, PartnerEventType type, ShowtimeId showtimeId,
                                             ReservationCode reservationCode, SeatSelection seats,
                                             LocalDateTime occurredAt, LocalDateTime receivedAt) {
        PartnerEventEntity event = new PartnerEventEntity();
        event.partnerId = partnerId;
        event.eventId = eventId;
        event.type = type;
        event.showtimeId = showtimeId.value();
        event.reservationCode = reservationCode == null ? null : reservationCode.value();
        event.seats = seats == null ? null : seats.asText();
        event.occurredAt = occurredAt;
        event.receivedAt = receivedAt;
        event.status = PartnerEventStatus.PENDING;
        return event;
    }

    /** Charge data of a CHARGE_* / INVOICE_ISSUED event (validated by the caller). */
    public PartnerEventEntity withCharge(String chargeId, ChargeMethod method, Money amount, String transactionId,
                                         LocalDateTime paidAt, String invoiceNumber) {
        this.chargeId = chargeId;
        this.chargeMethod = method;
        this.chargeAmount = amount == null ? null : amount.amount();
        this.transactionId = transactionId;
        this.paidAt = paidAt;
        this.invoiceNumber = invoiceNumber;
        return this;
    }

    public boolean hasCharge() {
        return chargeId != null;
    }

    public List<String> seatList() {
        return seats == null ? Collections.emptyList() : Arrays.asList(seats.split(SEPARATOR));
    }

    public boolean isPending() {
        return status == PartnerEventStatus.PENDING;
    }

    public void forwarded(LocalDateTime now) {
        if (!isPending()) {
            return;
        }
        forwardAttempts++;
        status = PartnerEventStatus.FORWARDED;
        forwardedAt = now;
    }

    /** One more failed delivery; FAILED once maxAttempts is reached. */
    public void forwardFailed(int maxAttempts) {
        if (!isPending()) {
            return;
        }
        forwardAttempts++;
        if (forwardAttempts >= maxAttempts) {
            status = PartnerEventStatus.FAILED;
        }
    }
}
