package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.card.CardIssuerClient;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationCode;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeRequestDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import com.huntercodexs.cinegate.partnersimulator.mapper.SimulatorMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Charges of the reservations (spec 026). The platform asks the charge, reads it and asks the refund; the customer
 * pays in the partner environment (simulated by the demo controls). Every outcome is announced to the platform
 * (CHARGE_* / INVOICE_ISSUED / INVOICE_CANCELED) after the commit.
 */
@Slf4j
@Service
@Transactional
public class ChargeService {

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    ChargeRepository chargeRepository;

    @Autowired
    PartnerEvents events;

    @Autowired
    Clock clock;

    @Autowired
    CardIssuerClient cardIssuers;

    /*the card checkout page of the partner (Cine Demo app, spec 034): <base>/<chargeId>*/
    @Value("${partner.checkout-base-url:http://localhost:4300/checkout}")
    String checkoutBaseUrl = "http://localhost:4300/checkout";

    /** One charge per reservation: asking again returns the existing charge (whatever its status). */
    public ChargeDto request(String reservationCode, ChargeRequestDto request) {
        ReservationEntity reservation = reservation(reservationCode);
        Optional<ChargeEntity> existing = chargeRepository.findByReservation(reservation);
        if (existing.isPresent()) {
            return toDto(existing.get());
        }
        ChargeEntity charge = ChargeEntity.request(reservation, ChargeMethod.valueOf(request.getMethod()),
                Money.of(request.getAmount()), request.getExpiresAt(), now());
        charge = chargeRepository.save(charge);
        log.info("Charge " + charge.getChargeId() + " requested for reservation " + reservationCode);
        return toDto(charge);
    }

    @Transactional(readOnly = true)
    public ChargeDto get(String reservationCode) {
        return toDto(byReservation(reservationCode));
    }

    /** Refund asked by the platform. Idempotent: an already refunded charge is returned as it is. */
    public ChargeDto refund(String reservationCode) {
        ChargeEntity charge = byReservation(reservationCode);
        if (charge.getMethod() == ChargeMethod.DEBIT_CARD && charge.getStatus() == ChargeStatus.PAID
                && charge.getCardIssuer() != null) {
            /*spec 043: the money goes back to the account first; the bank not answering -> 9026, asked again later*/
            cardIssuers.refund(charge.getCardIssuer(), charge.getReservation().getShowtime().getTenant(),
                    charge.getTransactionId());
        }
        if (charge.refund(now())) {
            log.info("Charge " + charge.getChargeId() + " refunded");
            publish(PartnerEventType.CHARGE_REFUNDED, charge);
            publishInvoiceCanceled(charge);
        }
        return toDto(charge);
    }

    /** Demo: the customer pays (or is refused) in the partner checkout/PIX. */
    public ChargeDto pay(String chargeId, boolean approved, boolean issueInvoice, boolean late) {
        ChargeEntity charge = byChargeId(chargeId);
        LocalDateTime now = now();
        if (!approved) {
            charge.refuse(now);
            publish(PartnerEventType.CHARGE_REFUSED, charge);
            return toDto(charge);
        }
        charge.pay("TX-" + UUID.randomUUID().toString().substring(0, 13).toUpperCase(), now, late);
        if (issueInvoice) {
            charge.issueInvoice(invoiceNumber(), now);
        }
        log.info("Charge " + charge.getChargeId() + " paid" + (late ? " (late)" : ""));
        publish(PartnerEventType.CHARGE_PAID, charge);
        return toDto(charge);
    }

    /**
     * PIX settled by the bank of the payer (spec 042): the end-to-end id of the transfer is the transaction id, the
     * seats are sold and the invoice issued at once, as in the checkout. The same end-to-end id again changes nothing.
     */
    public ChargeDto settlePix(String chargeId, String endToEndId) {
        ChargeEntity charge = byChargeId(chargeId);
        if (endToEndId.equals(charge.getTransactionId())) {
            return toDto(charge);
        }
        LocalDateTime now = now();
        charge.pay(endToEndId, now, false);
        charge.issueInvoice(invoiceNumber(), now);
        log.info("Charge " + charge.getChargeId() + " paid by PIX " + endToEndId);
        publish(PartnerEventType.CHARGE_PAID, charge);
        return toDto(charge);
    }

    /**
     * Debit authorized by the bank of the card (spec 043): the authorization code is the transaction id; seats sold and
     * invoice issued at once, as in the checkout.
     */
    public ChargeDto settleDebit(String chargeId, String issuerBin, String authorizationCode) {
        ChargeEntity charge = byChargeId(chargeId);
        LocalDateTime now = now();
        charge.pay(authorizationCode, now, false);
        charge.authorizedBy(issuerBin);
        charge.issueInvoice(invoiceNumber(), now);
        log.info("Charge " + charge.getChargeId() + " paid by debit card (" + authorizationCode + ")");
        publish(PartnerEventType.CHARGE_PAID, charge);
        return toDto(charge);
    }

    /** Demo: the partner issues the invoice of a paid charge later (INVOICE_ISSUED). */
    public ChargeDto issueInvoice(String chargeId) {
        ChargeEntity charge = byChargeId(chargeId);
        if (charge.issueInvoice(invoiceNumber(), now())) {
            publish(PartnerEventType.INVOICE_ISSUED, charge);
            publishInvoiceCanceled(charge);
        }
        return toDto(charge);
    }

    /** The reservation expired: its pending charge expires too. Returns whether there was a pending charge. */
    public boolean expireWith(ReservationEntity reservation) {
        Optional<ChargeEntity> charge = chargeRepository.findByReservation(reservation);
        if (!charge.isPresent() || !charge.get().expire(now())) {
            return false;
        }
        publish(PartnerEventType.CHARGE_EXPIRED, charge.get());
        return true;
    }

    /*spec 018, R4: the invoice of a refunded charge is canceled by the partner and announced*/
    private void publishInvoiceCanceled(ChargeEntity charge) {
        if (charge.getInvoiceCanceledAt() != null) {
            log.info("Invoice " + charge.getInvoiceNumber() + " of charge " + charge.getChargeId() + " canceled");
            publish(PartnerEventType.INVOICE_CANCELED, charge);
        }
    }

    private void publish(PartnerEventType type, ChargeEntity charge) {
        ReservationEntity reservation = charge.getReservation();
        PartnerEvent.Charge data = new PartnerEvent.Charge(charge.getChargeId(), charge.getMethod().name(),
                charge.getAmount().amount(), charge.getTransactionId(), charge.getPaidAt(), charge.getInvoiceNumber());
        events.publishAfterCommit(PartnerEvent.charge(type, clock.instant(), reservation.getShowtime().getId(),
                reservation.getCode().value(), data));
    }

    private static String invoiceNumber() {
        return "NFP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    String checkoutBaseUrl() {
        return checkoutBaseUrl;
    }

    private ChargeDto toDto(ChargeEntity charge) {
        return SimulatorMapper.toCharge(charge, checkoutBaseUrl);
    }

    private ReservationEntity reservation(String code) {
        return reservationRepository.findByCode(ReservationCode.of(code))
                .filter(reservation -> TenantContext.allows(reservation.getShowtime().getTenant()))
                .orElseThrow(() -> new ApiException(ApiError.RESERVATION_NOT_FOUND));
    }

    private ChargeEntity byReservation(String reservationCode) {
        return chargeRepository.findByReservation(reservation(reservationCode))
                .orElseThrow(() -> new ApiException(ApiError.CHARGE_NOT_FOUND));
    }

    private ChargeEntity byChargeId(String chargeId) {
        return chargeRepository.findByChargeId(chargeId)
                .filter(charge -> TenantContext.allows(charge.getReservation().getShowtime().getTenant()))
                .orElseThrow(() -> new ApiException(ApiError.CHARGE_NOT_FOUND));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }
}
