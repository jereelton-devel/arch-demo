package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.client.MailerClient;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.model.ProcessedPartnerEventEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.database.repository.ProcessedPartnerEventRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.dto.OrderResponseDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventAckDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventDto;
import com.huntercodexs.cinegate.order.dto.internal.PaymentEventDto;
import com.huntercodexs.cinegate.order.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Internal callbacks (only with the internal Access-Code; spec 003). Both may be delivered more than once and must
 * be idempotent: a repeated payment event finds the order already changed; a repeated partner event is ignored by
 * its eventId. A failure that must be retried (partner or payment unreachable) is answered with an error, so the
 * caller delivers it again.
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

    /* ---------------- payment events (CINEGATE-PAYMENT) ---------------- */

    public OrderResponseDto onPaymentEvent(String orderId, PaymentEventDto event) {
        PaymentResult.Status status = paymentStatus(event.getStatus());
        if (event.getOrderId() != null && !event.getOrderId().equals(orderId)) {
            throw invalid("orderId differs from the path");
        }
        OrderEntity order = repository.findByPublicId(orderId).orElseThrow(() -> new ApiException(ApiError.ORDER_NOT_FOUND));
        PaymentId paymentId = PaymentId.of(event.getPaymentId());
        if (order.getPaymentId() != null && !order.getPaymentId().equals(paymentId)) {
            throw invalid("payment " + paymentId + " is not the payment of the order");
        }
        return OrderMapper.toResponse(applyPayment(order, paymentId, status));
    }

    /** Applies the settled state of a payment (callback or reconciliation lookup). */
    public OrderEntity applyPayment(OrderEntity order, PaymentId paymentId, PaymentResult.Status status) {
        switch (status) {
            case APPROVED:
                return approved(order, paymentId);
            case REFUSED:
            case EXPIRED:
                return notPaid(order, paymentId, status);
            default:
                return order;
        }
    }

    private OrderEntity approved(OrderEntity order, PaymentId paymentId) {
        switch (order.getStatus()) {
            case PAYMENT_PENDING:
                return settlement.approve(order, paymentId, true);
            case PAID:
                /*repeated callback: completes the invoice/e-mail if a previous delivery failed in the middle*/
                return settlement.completePaid(order);
            case CANCELED:
            case REFUNDED:
                /*PIX paid after the order ended (expired, partner event, showtime canceled): refund*/
                if (order.getRefundRequestedAt() == null) {
                    log.warn("Order " + order.getPublicId() + " is " + order.getStatus() + ": payment " + paymentId
                            + " approved late, refunding");
                    order.requestRefund(paymentId, settlement.now());
                    order = repository.save(order);
                }
                return settlement.refund(order);
            default:
                throw invalid("order " + order.getPublicId() + " is " + order.getStatus());
        }
    }

    private OrderEntity notPaid(OrderEntity order, PaymentId paymentId, PaymentResult.Status status) {
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
            log.info("Order " + order.getPublicId() + " is " + order.getStatus() + ": payment " + status + " ignored");
            return order;
        }
        settlement.releaseQuietly(order);
        if (status == PaymentResult.Status.REFUSED) {
            order.refusePayment(paymentId, settlement.now());
        } else {
            order.cancelFor(CancelReason.EXPIRED, settlement.now());
        }
        log.info("Order " + order.getPublicId() + " canceled: PIX " + status);
        return repository.save(order);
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

    /*the partner already freed the seats: no release; a PIX paid later is refunded (approved on a CANCELED order)*/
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

    private static PaymentResult.Status paymentStatus(String value) {
        try {
            PaymentResult.Status status = PaymentResult.Status.valueOf(value);
            if (status == PaymentResult.Status.APPROVED || status == PaymentResult.Status.REFUSED
                    || status == PaymentResult.Status.EXPIRED) {
                return status;
            }
        } catch (IllegalArgumentException | NullPointerException e) {
            /*invalid below*/
        }
        throw invalid("status " + value);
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
