package com.huntercodexs.cinegate.partnersimulator.event;

import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Event sent to the platform (webhook). eventId is unique: the platform ignores a repeated delivery.
 */
@Getter
@ToString
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PartnerEvent {

    private final String eventId;
    private final PartnerEventType type;
    /*ISO-8601 UTC, e.g. 2026-12-03T12:00:00Z*/
    private final String occurredAt;
    private final String showtimeId;
    private final String reservationCode;
    private final List<String> seats;
    /*CHARGE_* and INVOICE_ISSUED only (spec 026)*/
    private final Charge charge;

    /*cinema that sends the event (spec 036): picks the credentials; never in the event body*/
    @JsonIgnore
    private String tenant;

    /** Sets the cinema of the event once (later calls change nothing). */
    public PartnerEvent fromTenant(String tenantCode) {
        if (this.tenant == null) {
            this.tenant = tenantCode;
        }
        return this;
    }

    private PartnerEvent(PartnerEventType type, Instant occurredAt, Long showtimeId, String reservationCode,
                         List<String> seats) {
        this(UUID.randomUUID().toString(), type, occurredAt, showtimeId, reservationCode, seats);
    }

    private PartnerEvent(String eventId, PartnerEventType type, Instant occurredAt, Long showtimeId,
                         String reservationCode, List<String> seats) {
        this(eventId, type, occurredAt, showtimeId, reservationCode, seats, null);
    }

    private PartnerEvent(String eventId, PartnerEventType type, Instant occurredAt, Long showtimeId,
                         String reservationCode, List<String> seats, Charge charge) {
        this.charge = charge;
        this.eventId = eventId;
        this.type = type;
        this.occurredAt = occurredAt.truncatedTo(ChronoUnit.SECONDS).toString();
        this.showtimeId = String.valueOf(showtimeId);
        this.reservationCode = reservationCode;
        this.seats = seats == null ? null : Collections.unmodifiableList(seats);
    }

    public static PartnerEvent reservation(PartnerEventType type, Instant occurredAt, Long showtimeId,
                                           String reservationCode, List<String> seats) {
        return new PartnerEvent(type, occurredAt, showtimeId, reservationCode, seats);
    }

    /** Demo controls (spec 022): any event, with a chosen eventId (null = new) and occurredAt. */
    public static PartnerEvent custom(String eventId, PartnerEventType type, Instant occurredAt, Long showtimeId,
                                      String reservationCode, List<String> seats) {
        return new PartnerEvent(eventId == null ? UUID.randomUUID().toString() : eventId, type, occurredAt, showtimeId,
                reservationCode, seats);
    }

    /** CHARGE_* or INVOICE_ISSUED of the charge of a reservation (spec 026). */
    public static PartnerEvent charge(PartnerEventType type, Instant occurredAt, Long showtimeId, String reservationCode,
                                      Charge charge) {
        return new PartnerEvent(UUID.randomUUID().toString(), type, occurredAt, showtimeId, reservationCode, null,
                charge);
    }

    /** Demo controls: an event with chosen charge data. */
    public static PartnerEvent custom(String eventId, PartnerEventType type, Instant occurredAt, Long showtimeId,
                                      String reservationCode, List<String> seats, Charge charge) {
        return new PartnerEvent(eventId == null ? UUID.randomUUID().toString() : eventId, type, occurredAt, showtimeId,
                reservationCode, seats, charge);
    }

    public static PartnerEvent seatsChanged(Instant occurredAt, Long showtimeId, List<String> seats) {
        return new PartnerEvent(PartnerEventType.SEATS_CHANGED, occurredAt, showtimeId, null, seats);
    }

    public static PartnerEvent showtimeCanceled(Instant occurredAt, Long showtimeId) {
        return new PartnerEvent(PartnerEventType.SHOWTIME_CANCELED, occurredAt, showtimeId, null, null);
    }

    /** Charge data of the event: no personal data of the payer (spec 026, R2). */
    @Getter
    @ToString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Charge {
        private final String chargeId;
        private final String method;
        private final BigDecimal amount;
        private final String transactionId;
        /*ISO-8601 UTC*/
        private final String paidAt;
        private final String invoiceNumber;

        public Charge(String chargeId, String method, BigDecimal amount, String transactionId, LocalDateTime paidAt,
                      String invoiceNumber) {
            this.chargeId = chargeId;
            this.method = method;
            this.amount = amount;
            this.transactionId = transactionId;
            this.paidAt = paidAt == null ? null : paidAt.toInstant(ZoneOffset.UTC).toString();
            this.invoiceNumber = invoiceNumber;
        }
    }
}
