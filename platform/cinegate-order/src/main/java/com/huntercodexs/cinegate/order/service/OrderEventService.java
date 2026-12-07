package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.client.MailerClient;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.model.ProcessedPartnerEventEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.database.repository.ProcessedPartnerEventRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventAckDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Partner events forwarded by CINEGATE-PARTNER-INTEGRATION (only with the internal Access-Code; specs 003 and 026).
 * They may be delivered more than once and must be idempotent: a repeated event is ignored by its eventId, and every
 * change checks the current status of the order. A failure that must be retried (partner unreachable) is answered
 * with an error, so the caller delivers it again. {@link #applyCharge} is the single rule for the status of a partner
 * charge, used by the events, the payment request and the reconciliation.
 */
@Slf4j
@Service
public class OrderEventService {

    static final String PROCESSED = "PROCESSED";
    static final String DUPLICATE = "DUPLICATE";

    @Autowired
    OrderRepository repository;

    @Autowired
    ProcessedPartnerEventRepository processedEvents;

    @Autowired
    OrderSettlement settlement;

    @Autowired
    MailerClient mailerClient;

    /* ---------------- charge of the partner (spec 026) ---------------- */

    /** Applies the status of the partner charge of the order (event, payment request or reconciliation lookup). */
    public OrderEntity applyCharge(OrderEntity order, PartnerCharge charge) {
        if (!order.isCharge(charge.getChargeId())) {
            log.warn("Order " + order.getPublicId() + ": charge " + charge.getChargeId() + " is not the order charge "
                    + order.getChargeId() + "; ignored");
            return order;
        }
        switch (charge.getStatus()) {
            case PAID:
                return chargePaid(order, charge);
            case REFUSED:
            case EXPIRED:
                return chargeEnded(order, charge);
            case REFUNDED:
                return chargeRefunded(order);
            default:
                return order;
        }
    }

    private OrderEntity chargePaid(OrderEntity order, PartnerCharge charge) {
        if ((order.getStatus() == OrderStatus.CONFIRMED || order.getStatus() == OrderStatus.PAYMENT_PENDING)
                && order.isPaidLate(charge)) {
            /*paid after the deadline, before the order expired here: the seats were not sold (D3)*/
            log.warn("Order " + order.getPublicId() + ": charge " + charge.getChargeId() + " paid after the deadline");
            settlement.releaseQuietly(order);
            order.cancelFor(CancelReason.EXPIRED, settlement.now());
        }
        switch (order.getStatus()) {
            case CONFIRMED:
                /*the answer of the charge request was lost: the charge exists in the partner*/
                order.awaitCharge(charge, settlement.now());
                return settlement.paid(repository.save(order), charge);
            case PAYMENT_PENDING:
                return settlement.paid(order, charge);
            case PAID:
                /*repeated event: keeps a late invoice and completes the e-mail if a previous delivery failed*/
                if (order.attachInvoice(charge.getInvoiceNumber(), settlement.now())) {
                    order = repository.save(order);
                }
                return settlement.completePaid(order);
            case CANCELED:
                /*paid after the order ended (expired, refused, showtime canceled): refund (D3)*/
                if (order.getLateChargeAt() == null) {
                    log.warn("Order " + order.getPublicId() + " is CANCELED: charge " + charge.getChargeId()
                            + " paid late, asking the refund");
                    order.lateCharge(charge, settlement.now());
                    order = repository.save(order);
                }
                return settlement.refund(order);
            default:
                log.info("Order " + order.getPublicId() + " is " + order.getStatus() + ": charge PAID ignored");
                return order;
        }
    }

    private OrderEntity chargeEnded(OrderEntity order, PartnerCharge charge) {
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING && order.getStatus() != OrderStatus.CONFIRMED) {
            log.info("Order " + order.getPublicId() + " is " + order.getStatus() + ": charge " + charge.getStatus()
                    + " ignored");
            return order;
        }
        /*the partner already released the seats; the release is tolerated*/
        settlement.releaseQuietly(order);
        order.cancelFor(charge.getStatus() == PartnerCharge.Status.REFUSED ? CancelReason.PAYMENT_REFUSED
                : CancelReason.EXPIRED, settlement.now());
        log.info("Order " + order.getPublicId() + " canceled: charge " + charge.getStatus());
        return repository.save(order);
    }

    private OrderEntity chargeRefunded(OrderEntity order) {
        if (order.isRefundPending()) {
            order.refunded(settlement.now());
            log.info("Order " + order.getPublicId() + ": refund confirmed by the partner");
            return repository.save(order);
        }
        if (order.getStatus() == OrderStatus.PAID) {
            order.refundedByThePartner(settlement.now());
            log.info("Order " + order.getPublicId() + " refunded by the partner on its own");
            return repository.save(order);
        }
        return order;
    }

    /* ---------------- partner events (CINEGATE-PARTNER-INTEGRATION) ---------------- */

    public PartnerEventAckDto onPartnerEvent(PartnerEventDto event) {
        PartnerEventType type = partnerEventType(event.getType());
        PartnerId partnerId = PartnerId.of(event.getPartnerId());
        if (processedEvents.existsByPartnerIdAndEventId(partnerId, event.getEventId())) {
            log.info("Partner event " + event.getEventId() + " already processed");
            return new PartnerEventAckDto(event.getEventId(), DUPLICATE, 0);
        }
        int changed;
        switch (type) {
            case RESERVATION_EXPIRED:
                changed = reservationEnded(partnerId, reservationCode(event), CancelReason.EXPIRED);
                break;
            case RESERVATION_RELEASED:
                changed = reservationEnded(partnerId, reservationCode(event), CancelReason.PARTNER_RELEASED);
                break;
            case SHOWTIME_CANCELED:
                changed = showtimeCanceled(partnerId, showtimeId(event));
                break;
            case CHARGE_PAID:
            case CHARGE_REFUSED:
            case CHARGE_EXPIRED:
            case CHARGE_REFUNDED:
                changed = chargeEvent(partnerId, reservationCode(event), charge(event, type));
                break;
            case INVOICE_ISSUED:
                changed = invoiceIssued(partnerId, reservationCode(event), charge(event, type));
                break;
            case INVOICE_CANCELED:
                changed = invoiceCanceled(partnerId, reservationCode(event), charge(event, type));
                break;
            default:
                log.info("Partner " + partnerId + " event " + type + " (showtime " + event.getShowtimeId() + ", seats "
                        + event.getSeats() + "): nothing to change");
                changed = 0;
        }
        try {
            processedEvents.save(new ProcessedPartnerEventEntity(partnerId, event.getEventId(), type.name(), changed,
                    settlement.now()));
        } catch (DataIntegrityViolationException e) {
            /*the same event processed at the same time: the order changes are idempotent*/
            return new PartnerEventAckDto(event.getEventId(), DUPLICATE, changed);
        }
        return new PartnerEventAckDto(event.getEventId(), PROCESSED, changed);
    }

    /*the partner already freed the seats: no release; a charge paid later is refunded (paid on a CANCELED order)*/
    private int reservationEnded(PartnerId partnerId, ReservationCode code, CancelReason reason) {
        int changed = 0;
        for (OrderEntity order : repository.findByPartnerIdAndReservationCode(partnerId, code)) {
            if (!order.getStatus().isOpen()) {
                log.info("Order " + order.getPublicId() + " is " + order.getStatus() + ": reservation event ignored");
                continue;
            }
            order.cancelFor(reason, settlement.now());
            repository.save(order);
            log.info("Order " + order.getPublicId() + " canceled by the partner: " + reason);
            changed++;
        }
        return changed;
    }

    private int chargeEvent(PartnerId partnerId, ReservationCode code, PartnerCharge charge) {
        int changed = 0;
        for (OrderEntity order : repository.findByPartnerIdAndReservationCode(partnerId, code)) {
            OrderStatus before = order.getStatus();
            boolean refundBefore = order.isRefundPending();
            OrderEntity after = applyCharge(order, charge);
            if (after.getStatus() != before || after.isRefundPending() != refundBefore) {
                changed++;
            }
        }
        return changed;
    }

    /*spec 026 (D1): the invoice of the tickets is issued by the partner*/
    private int invoiceIssued(PartnerId partnerId, ReservationCode code, PartnerCharge charge) {
        if (charge.getInvoiceNumber() == null) {
            throw invalid("charge.invoiceNumber required for INVOICE_ISSUED");
        }
        int changed = 0;
        for (OrderEntity order : repository.findByPartnerIdAndReservationCode(partnerId, code)) {
            if (order.isCharge(charge.getChargeId()) && order.attachInvoice(charge.getInvoiceNumber(), settlement.now())) {
                repository.save(order);
                log.info("Order " + order.getPublicId() + ": invoice " + charge.getInvoiceNumber() + " of the partner");
                changed++;
            }
        }
        return changed;
    }

    /*spec 018 (R4): the partner canceled the invoice of a refunded charge; only the invoice the order has*/
    private int invoiceCanceled(PartnerId partnerId, ReservationCode code, PartnerCharge charge) {
        if (charge.getInvoiceNumber() == null) {
            throw invalid("charge.invoiceNumber required for INVOICE_CANCELED");
        }
        int changed = 0;
        for (OrderEntity order : repository.findByPartnerIdAndReservationCode(partnerId, code)) {
            if (!order.isCharge(charge.getChargeId())) {
                continue;
            }
            if (order.cancelInvoice(charge.getInvoiceNumber(), charge.getInvoiceCanceledAt(), settlement.now())) {
                repository.save(order);
                log.info("Order " + order.getPublicId() + ": invoice " + charge.getInvoiceNumber()
                        + " canceled by the partner");
                changed++;
            } else if (order.getInvoiceCanceledAt() == null) {
                log.warn("Order " + order.getPublicId() + ": invoice " + charge.getInvoiceNumber()
                        + " canceled by the partner is not the order invoice (" + order.getInvoiceNumber() + "); ignored");
            }
        }
        return changed;
    }

    private static PartnerCharge charge(PartnerEventDto event, PartnerEventType type) {
        PartnerEventDto.Charge data = event.getCharge();
        if (data == null || data.getChargeId() == null) {
            throw invalid("charge.chargeId required for " + type);
        }
        if (type == PartnerEventType.CHARGE_PAID && data.getTransactionId() == null) {
            throw invalid("charge.transactionId required for " + type);
        }
        PartnerCharge.Status status = type == PartnerEventType.INVOICE_ISSUED ? PartnerCharge.Status.PAID
                : type == PartnerEventType.INVOICE_CANCELED ? PartnerCharge.Status.REFUNDED
                : PartnerCharge.Status.valueOf(type.name().substring("CHARGE_".length()));
        try {
            return new PartnerCharge(ChargeId.of(data.getChargeId()), status,
                    data.getMethod() == null ? null : ChargeMethod.valueOf(data.getMethod()), null, null, null,
                    data.getTransactionId(), data.getPaidAt(),
                    data.getInvoiceNumber() == null ? null : InvoiceNumber.of(data.getInvoiceNumber()),
                    type == PartnerEventType.INVOICE_CANCELED ? event.getOccurredAt() : null);
        } catch (IllegalArgumentException e) {
            throw invalid(e.getMessage());
        }
    }

    private int showtimeCanceled(PartnerId partnerId, ShowtimeId showtimeId) {
        int changed = 0;
        List<OrderEntity> orders = repository.findByPartnerIdAndShowtimeId(partnerId, showtimeId);
        for (OrderEntity order : orders) {
            if (order.getStatus().isOpen()) {
                order.cancelFor(CancelReason.SHOWTIME_CANCELED, settlement.now());
                order = repository.save(order);
                mailerClient.send(order.getUserId(), "Sessão cancelada - pedido " + order.getPublicId(),
                        "A sessão de " + order.getMovieTitle() + " em " + order.getStartsAt()
                                + " (UTC) foi cancelada pelo cinema e o seu pedido foi cancelado.\n");
                changed++;
            } else if (order.getStatus() == OrderStatus.PAID) {
                settlement.refundForCanceledShowtime(order);
                changed++;
            } else if (order.isRefundPending()) {
                settlement.refund(order);
            }
        }
        log.info("Partner " + partnerId + " canceled showtime " + showtimeId + ": " + changed + " order(s) changed");
        return changed;
    }

    private static PartnerEventType partnerEventType(String value) {
        try {
            return PartnerEventType.valueOf(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw invalid("type " + value);
        }
    }

    private static ReservationCode reservationCode(PartnerEventDto event) {
        if (event.getReservationCode() == null) {
            throw invalid("reservationCode required for " + event.getType());
        }
        return ReservationCode.of(event.getReservationCode());
    }

    private static ShowtimeId showtimeId(PartnerEventDto event) {
        if (event.getShowtimeId() == null) {
            throw invalid("showtimeId required for " + event.getType());
        }
        return ShowtimeId.of(event.getShowtimeId());
    }

    private static ApiException invalid(String detail) {
        return new ApiException(ApiError.INVALID_CALLBACK, ApiError.INVALID_CALLBACK.getMessage() + " [" + detail + "]");
    }
}
