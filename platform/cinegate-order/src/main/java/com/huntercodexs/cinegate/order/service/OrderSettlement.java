package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.client.MailerClient;
import com.huntercodexs.cinegate.order.client.PartnerIntegrationClient;
import com.huntercodexs.cinegate.order.client.UsersClient;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.model.OrderItem;
import com.huntercodexs.cinegate.order.database.model.Ticket;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.CancelReason;
import com.huntercodexs.cinegate.order.domain.PartnerCharge;
import com.huntercodexs.cinegate.order.domain.TicketHolder;
import com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Steps shared by the checkout, the internal callbacks and the reconciliation (specs 003 and 026): expire an order,
 * settle a charge paid in the partner (tickets and e-mail; the partner already sold the seats and issues the
 * invoice) and ask the partner to refund. Every method saves the order and returns the saved instance (use it: the
 * order has a @Version).
 */
@Slf4j
@Component
public class OrderSettlement {

    @Autowired
    OrderRepository repository;

    @Autowired
    PartnerIntegrationClient partnerClient;

    @Autowired
    MailerClient mailerClient;

    @Autowired
    UsersClient usersClient;

    @Autowired
    Clock clock;

    /*tolerance after the reservation end for a charge in flight (clock differences, event delay)*/
    @Value("${order.charge-grace-seconds:30}")
    long chargeGraceSeconds = 30;

    /*tickets e-mail attempts before the reconciliation gives up (spec 018, R2)*/
    @Value("${order.tickets-mail.max-attempts:10}")
    int ticketsMailMaxAttempts = 10;

    public long chargeGraceSeconds() {
        return chargeGraceSeconds;
    }

    public int ticketsMailMaxAttempts() {
        return ticketsMailMaxAttempts;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    /** The reservation end plus the charge tolerance has passed. */
    public boolean isPastGrace(OrderEntity order) {
        return order.getExpiresAt() != null && !now().isBefore(order.getExpiresAt().plusSeconds(chargeGraceSeconds));
    }

    /** Open order whose reservation is over: release (failure tolerated) and CANCELED(EXPIRED). */
    public OrderEntity expire(OrderEntity order) {
        releaseQuietly(order);
        order.cancelFor(CancelReason.EXPIRED, now());
        log.info("Order " + order.getPublicId() + " canceled: reservation expired");
        return repository.save(order);
    }

    /*the partner releases expired reservations by itself; a failure here must not keep the order open*/
    public void releaseQuietly(OrderEntity order) {
        try {
            partnerClient.release(order.getPartnerId(), order.getReservationCode());
        } catch (ApiException e) {
            log.warn("Order " + order.getPublicId() + ": release failed (" + e.getMessage() + "); the partner expires it");
        }
    }

    /** Charge paid in the partner (seats already sold there, D7): PAID, invoice if told, tickets e-mail. */
    public OrderEntity paid(OrderEntity order, PartnerCharge charge) {
        order.markPaid(charge, now());
        order.attachInvoice(charge.getInvoiceNumber(), now());
        log.info("Order " + order.getPublicId() + " paid in the partner (transaction " + charge.getTransactionId() + ")");
        return completePaid(repository.save(order));
    }

    /**
     * Tickets e-mail of a PAID order, only once (a repeated event or the reconciliation completes what is missing).
     * A failure counts an attempt (spec 018, R2); at the limit the reconciliation stops and the error is logged.
     */
    public OrderEntity completePaid(OrderEntity order) {
        if (order.isTicketsSent()) {
            return order;
        }
        if (mailerClient.send(order.getUserId(), "Seus ingressos - pedido " + order.getPublicId(),
                ticketsMessage(order, holder(order)))) {
            order.markTicketsSent(now());
        } else if (order.ticketsMailFailed(now()) == ticketsMailMaxAttempts) {
            log.error("Order " + order.getPublicId() + ": tickets e-mail failed " + ticketsMailMaxAttempts
                    + " times; not retried anymore");
        }
        return repository.save(order);
    }

    /** Showtime canceled by the partner: PAID -> REFUNDED, refund and e-mail. */
    public OrderEntity refundForCanceledShowtime(OrderEntity order) {
        order.refundForCanceledShowtime(now());
        order = repository.save(order);
        mailerClient.send(order.getUserId(), "Sessão cancelada - pedido " + order.getPublicId(),
                "A sessão de " + order.getMovieTitle() + " em " + order.getStartsAt() + " (UTC) foi cancelada pelo cinema.\n"
                        + "O valor pago será estornado.\n");
        return refund(order);
    }

    /** Paid order canceled by the customer (spec 033): e-mail and the refund asked to the partner. */
    public OrderEntity canceledByTheCustomer(OrderEntity order) {
        mailerClient.send(order.getUserId(), "Compra cancelada - pedido " + order.getPublicId(),
                "Sua compra para " + order.getMovieTitle() + " em " + order.getStartsAt() + " (UTC) foi cancelada.\n"
                        + "O valor pago será estornado pelo cinema.\n");
        return refund(order);
    }

    /**
     * Refund requested and not done yet: asks the partner (idempotent). Done when the partner answers REFUNDED (or
     * later by CHARGE_REFUNDED); a failure is retried by the reconciliation.
     */
    public OrderEntity refund(OrderEntity order) {
        if (!order.isRefundPending()) {
            return order;
        }
        PartnerCharge charge;
        try {
            charge = partnerClient.refundCharge(order.getPartnerId(), order.getReservationCode());
        } catch (ApiException e) {
            log.warn("Order " + order.getPublicId() + ": refund of charge " + order.getChargeId() + " failed ("
                    + e.getMessage() + "); the reconciliation retries");
            return order;
        }
        if (charge.getStatus() != PartnerCharge.Status.REFUNDED) {
            log.info("Order " + order.getPublicId() + ": refund asked, charge " + charge.getStatus());
            return order;
        }
        order.refunded(now());
        log.info("Order " + order.getPublicId() + ": charge " + order.getChargeId() + " refunded by the partner");
        return repository.save(order);
    }

    /*holder of the tickets e-mail (spec 016, R9): masked; a failure only leaves the line out*/
    private TicketHolder holder(OrderEntity order) {
        try {
            UserCallResponseDto user = usersClient.summary(order.getUserId());
            return user == null ? null : TicketHolder.of(user.getName(), user.getDocument());
        } catch (ApiException e) {
            log.warn("Order " + order.getPublicId() + ": holder of the tickets not read (" + e.getMessage() + ")");
            return null;
        }
    }

    static String ticketsMessage(OrderEntity order) {
        return ticketsMessage(order, null);
    }

    static String ticketsMessage(OrderEntity order, TicketHolder holder) {
        StringBuilder body = new StringBuilder()
                .append("Pagamento aprovado! Pedido ").append(order.getPublicId()).append("\n\n")
                .append("Filme: ").append(order.getMovieTitle()).append("\n")
                .append("Sessão: ").append(order.getStartsAt()).append(" (UTC)\n")
                .append("Total: R$ ").append(order.getTotal().amount().toPlainString()).append("\n");
        if (order.getInvoiceNumber() != null) {
            body.append("Nota: ").append(order.getInvoiceNumber()).append("\n");
        }
        if (holder != null) {
            body.append("Titular: ").append(holder).append("\n");
        }
        body.append("\n")
                .append("Ingressos (apresente o código na entrada):\n");
        for (Ticket ticket : order.getTickets()) {
            body.append("- assento ").append(ticket.getSeat().value());
            order.item(ticket.getSeat()).map(OrderItem::getTicketType).flatMap(order::ticketType)
                    .ifPresent(type -> body.append(" (").append(type.getLabel()).append(")"));
            body.append(": ").append(ticket.getCode().value()).append("\n");
        }
        return body.toString();
    }
}
