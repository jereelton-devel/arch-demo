package com.huntercodexs.cinegate.partnerintegration.service;

import com.huntercodexs.cinegate.partnerintegration.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnerintegration.domain.Money;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerEventChargeDto;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiError;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.config.partner.PartnerCredentials;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerEventAckDto;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerEventDto;
import com.huntercodexs.cinegate.partnerintegration.event.PartnerEventForwarder;
import com.huntercodexs.cinegate.partnerintegration.webhook.WebhookSignatureVerifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Receives the events of the partner systems (webhook through CINEGATE-ROUTER). In this order:
 * <ol>
 *   <li>partner identified by X-Partner-Code (injected by the ROUTER from the partner Access-Code) -> else 403 8008;</li>
 *   <li>HMAC signature over the raw body with the secret of THAT partner -> else 401 8010;</li>
 *   <li>X-Timestamp within the tolerance window (anti-replay) -> else 401 8011;</li>
 *   <li>event parsed and validated -> else 400 8009; partnerId of another partner -> 403 8008;</li>
 *   <li>stored (eventId unique per partner: a repetition is acknowledged without processing) and forwarded to
 *   CINEGATE-ORDER in the background.</li>
 * </ol>
 * The secret and the signature are never logged.
 */
@Slf4j
@Service
public class PartnerEventService {

    public static final String ACCEPTED = "ACCEPTED";
    public static final String DUPLICATE = "DUPLICATE";
    private static final Pattern EVENT_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    @Autowired
    PartnerRepository partnerRepository;

    @Autowired
    PartnerEventRepository eventRepository;

    @Autowired
    PartnerCredentials credentials;

    @Autowired
    PartnerEventForwarder forwarder;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    Clock clock;

    @Value("${partner.webhook-tolerance-seconds:300}")
    long toleranceSeconds;

    public PartnerEventAckDto receive(String partnerCodeHeader, String timestamp, String signature, byte[] body) {
        PartnerEntity partner = partner(partnerCodeHeader);
        authenticate(partner, timestamp, signature, body);
        PartnerEventDto event = parse(body);
        PartnerEventEntity received = validate(partner, event);

        Optional<PartnerEventEntity> existing = eventRepository.findByPartnerIdAndEventId(partner.getId(),
                received.getEventId());
        if (existing.isPresent()) {
            log.info("Repeated partner event ignored: " + partner.getCode() + " " + received.getEventId());
            return new PartnerEventAckDto(received.getEventId(), DUPLICATE);
        }
        PartnerEventEntity saved;
        try {
            saved = eventRepository.save(received);
        } catch (DataIntegrityViolationException e) {
            /*the same event delivered twice at the same time: the other delivery stored it*/
            log.info("Repeated partner event ignored (concurrent): " + partner.getCode() + " " + received.getEventId());
            return new PartnerEventAckDto(received.getEventId(), DUPLICATE);
        }
        log.info("Partner event received: " + partner.getCode() + " " + saved.getType() + " " + saved.getEventId());
        forwarder.forwardAsync(saved.getId());
        return new PartnerEventAckDto(saved.getEventId(), ACCEPTED);
    }

    private PartnerEntity partner(String partnerCodeHeader) {
        PartnerScope scope;
        try {
            scope = PartnerScope.fromHeader(partnerCodeHeader);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ApiError.PARTNER_FORBIDDEN);
        }
        if (!scope.isPartner()) {
            throw new ApiException(ApiError.PARTNER_FORBIDDEN);
        }
        return partnerRepository.findByCode(scope.partnerCode())
                .orElseThrow(() -> new ApiException(ApiError.PARTNER_FORBIDDEN));
    }

    private void authenticate(PartnerEntity partner, String timestamp, String signature, byte[] body) {
        Optional<String> secret = credentials.webhookSecretOf(partner.getCode());
        if (!secret.isPresent()) {
            log.error("No webhook secret configured for partner " + partner.getCode());
            throw new ApiException(ApiError.INVALID_SIGNATURE);
        }
        if (!WebhookSignatureVerifier.isValid(secret.get(), timestamp, body, signature)) {
            log.warn("Partner event with missing or invalid signature: " + partner.getCode());
            throw new ApiException(ApiError.INVALID_SIGNATURE);
        }
        if (!WebhookSignatureVerifier.isWithinWindow(timestamp, clock.instant().getEpochSecond(), toleranceSeconds)) {
            log.warn("Partner event out of the time window: " + partner.getCode() + " X-Timestamp=" + timestamp);
            throw new ApiException(ApiError.TIMESTAMP_OUT_OF_WINDOW);
        }
    }

    private PartnerEventDto parse(byte[] body) {
        try {
            PartnerEventDto event = objectMapper.readValue(body, PartnerEventDto.class);
            if (event == null) {
                throw invalid("empty body");
            }
            return event;
        } catch (IOException e) {
            throw invalid("unreadable body");
        }
    }

    private PartnerEventEntity validate(PartnerEntity partner, PartnerEventDto event) {
        if (event.getPartnerId() != null && !event.getPartnerId().equals(partner.getPublicId())) {
            log.warn("Partner " + partner.getCode() + " sent an event of partner " + event.getPartnerId());
            throw new ApiException(ApiError.PARTNER_FORBIDDEN);
        }
        if (event.getEventId() == null || !EVENT_ID.matcher(event.getEventId()).matches()) {
            throw invalid("eventId");
        }
        PartnerEventType type = type(event.getType());
        try {
            ShowtimeId showtimeId = ShowtimeId.of(event.getShowtimeId());
            ReservationCode reservationCode = event.getReservationCode() == null ? null
                    : ReservationCode.of(event.getReservationCode());
            SeatSelection seats = event.getSeats() == null ? null : SeatSelection.of(event.getSeats());
            if (type.requiresReservation() && reservationCode == null) {
                throw invalid("reservationCode");
            }
            if (type.requiresSeats() && seats == null) {
                throw invalid("seats");
            }
            PartnerEventEntity received = PartnerEventEntity.receive(partner.getId(), event.getEventId(), type,
                    showtimeId, reservationCode, seats, occurredAt(event.getOccurredAt()),
                    LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
            return type.requiresCharge() ? withCharge(received, type, event.getCharge()) : received;
        } catch (IllegalArgumentException e) {
            throw invalid(e.getMessage());
        }
    }

    /*spec 026: CHARGE_PAID carries the proof of payment; INVOICE_ISSUED the invoice of the partner;
    spec 018: INVOICE_CANCELED the canceled invoice*/
    private static PartnerEventEntity withCharge(PartnerEventEntity received, PartnerEventType type,
                                                 PartnerEventChargeDto charge) {
        if (charge == null || charge.getChargeId() == null || !EVENT_ID.matcher(charge.getChargeId()).matches()) {
            throw invalid("charge.chargeId");
        }
        ChargeMethod method = charge.getMethod() == null ? null : ChargeMethod.valueOf(charge.getMethod());
        Money amount = charge.getAmount() == null ? null : Money.of(charge.getAmount());
        String transactionId = text(charge.getTransactionId(), 64, "charge.transactionId");
        String invoiceNumber = text(charge.getInvoiceNumber(), 30, "charge.invoiceNumber");
        LocalDateTime paidAt = charge.getPaidAt() == null ? null : instant(charge.getPaidAt(), "charge.paidAt");
        if (type == PartnerEventType.CHARGE_PAID
                && (method == null || amount == null || transactionId == null || paidAt == null)) {
            throw invalid("charge.method, amount, transactionId and paidAt required for " + type);
        }
        if ((type == PartnerEventType.INVOICE_ISSUED || type == PartnerEventType.INVOICE_CANCELED)
                && invoiceNumber == null) {
            throw invalid("charge.invoiceNumber");
        }
        return received.withCharge(charge.getChargeId(), method, amount, transactionId, paidAt, invoiceNumber);
    }

    private static String text(String value, int max, String field) {
        if (value == null) {
            return null;
        }
        if (value.trim().isEmpty() || value.length() > max) {
            throw invalid(field);
        }
        return value;
    }

    private static PartnerEventType type(String type) {
        try {
            return PartnerEventType.valueOf(String.valueOf(type));
        } catch (IllegalArgumentException e) {
            throw invalid("type");
        }
    }

    private static LocalDateTime occurredAt(String value) {
        if (value == null) {
            throw invalid("occurredAt");
        }
        return instant(value, "occurredAt");
    }

    private static LocalDateTime instant(String value, String field) {
        try {
            return LocalDateTime.ofInstant(Instant.parse(value), ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
        } catch (DateTimeParseException e) {
            throw invalid(field);
        }
    }

    private static ApiException invalid(String detail) {
        return new ApiException(ApiError.INVALID_EVENT, ApiError.INVALID_EVENT.getMessage() + " [" + detail + "]");
    }
}
