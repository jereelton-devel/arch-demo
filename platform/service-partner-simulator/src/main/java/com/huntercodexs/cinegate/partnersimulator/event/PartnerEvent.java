package com.huntercodexs.cinegate.partnersimulator.event;

import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.ToString;

import java.time.Instant;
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

    private PartnerEvent(PartnerEventType type, Instant occurredAt, Long showtimeId, String reservationCode,
                         List<String> seats) {
        this.eventId = UUID.randomUUID().toString();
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

    public static PartnerEvent seatsChanged(Instant occurredAt, Long showtimeId, List<String> seats) {
        return new PartnerEvent(PartnerEventType.SEATS_CHANGED, occurredAt, showtimeId, null, seats);
    }

    public static PartnerEvent showtimeCanceled(Instant occurredAt, Long showtimeId) {
        return new PartnerEvent(PartnerEventType.SHOWTIME_CANCELED, occurredAt, showtimeId, null, null);
    }
}
