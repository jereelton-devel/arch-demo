package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.client.InvoiceClient;
import com.huntercodexs.cinegate.order.client.MailerClient;
import com.huntercodexs.cinegate.order.client.PartnerIntegrationClient;
import com.huntercodexs.cinegate.order.client.PaymentClient;
import com.huntercodexs.cinegate.order.client.UsersClient;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.model.OrderItem;
import com.huntercodexs.cinegate.order.database.model.Ticket;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.CancelReason;
import com.huntercodexs.cinegate.order.domain.InvoiceNumber;
import com.huntercodexs.cinegate.order.domain.PaymentId;
import com.huntercodexs.cinegate.order.domain.TicketHolder;
import com.huntercodexs.cinegate.order.dto.sales.InvoiceBuyerCallDto;
import com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Steps shared by the checkout, the internal callbacks and the reconciliation (spec 003): expire an order, settle an
 * approved payment (confirm the seats in the partner, tickets, invoice, e-mail), compensate a lost reservation and
 * refund. Every method saves the order and returns the saved instance (use it: the order has a @Version).
 */
@Slf4j
@Component
public class OrderSettlement {

    @Autowired
    OrderRepository repository;

    @Autowired
    PartnerIntegrationClient partnerClient;

    @Autowired
    PaymentClient paymentClient;

    @Autowired
    InvoiceClient invoiceClient;

    @Autowired
    MailerClient mailerClient;

    @Autowired
    UsersClient usersClient;

    @Autowired
    Clock clock;

    /*tolerance after the reservation end for a PIX in flight (clock differences, callback delay)*/
    @Value("${order.pix-grace-seconds:30}")
    long pixGraceSeconds = 30;

    public long pixGraceSeconds() {
        return pixGraceSeconds;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    /** The reservation end plus the PIX tolerance has passed. */
    public boolean isPastGrace(OrderEntity order) {
        return order.getExpiresAt() != null && !now().isBefore(order.getExpiresAt().plusSeconds(pixGraceSeconds));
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

    /**
     * Payment approved: confirm the seats in the partner, PAID, invoice and tickets e-mail. If the partner refuses the
     * confirmation (reservation expired or released) the order is compensated: CANCELED(RESERVATION_LOST), refund and
     * e-mail. With retryTransient, a communication failure with the partner before the PIX tolerance ends is thrown
     * (the callback is retried); otherwise it is compensated too (the card checkout cannot wait).
     */
    public OrderEntity approve(OrderEntity order, PaymentId paymentId, boolean retryTransient) {
        try {
            partnerClient.confirm(order.getPartnerId(), order.getReservationCode());
        } catch (ApiException e) {
            if (retryTransient && e.getErrorCode() == ApiError.PARTNER_INTEGRATION_FAIL.getErrorCode()
                    && !isPastGrace(order)) {
                throw e;
            }
            return loseReservation(order, paymentId, e);
        }
        order.markPaid(paymentId, now());
        return completePaid(repository.save(order));
    }

    /** Invoice and tickets e-mail of a PAID order, each only once (a repeated callback completes what is missing). */
    public OrderEntity completePaid(OrderEntity order) {
        if (order.getInvoiceNumber() == null) {
            /*spec 016: buyer only with "CPF na nota"; otherwise no personal data goes to CINEGATE-INVOICE*/
            InvoiceBuyerCallDto buyer = order.isDocumentOnInvoice()
                    ? usersClient.invoiceIdentity(order.getUserId(), order.getPublicId()).orElse(null)
                    : null;
            InvoiceNumber invoice = invoiceClient.issue(order.getPublicId(), order.getPartnerId(), order.getTotal(),
                    "Ingressos " + order.getMovieTitle() + " - pedido " + order.getPublicId(), buyer);
            order.attachInvoice(invoice, now());
            order = repository.save(order);
        }
        if (!order.isTicketsSent()
                && mailerClient.send(order.getUserId(), "Seus ingressos - pedido " + order.getPublicId(),
                ticketsMessage(order, holder(order)))) {
            order.markTicketsSent(now());
            order = repository.save(order);
        }
        return order;
    }

    /*
     * The reservation is also released (failure tolerated): after a communication failure (e.g. timeout) the partner
     * may still apply the confirmation later, and a seat would stay SOLD for a refunded order (spec 022). If the
     * partner had already refused (expired/released), the release changes nothing.
     */
    private OrderEntity loseReservation(OrderEntity order, PaymentId paymentId, ApiException cause) {
        log.warn("Order " + order.getPublicId() + ": seats not confirmed after the payment (" + cause.getMessage()
                + "); releasing and refunding");
        releaseQuietly(order);
        order.loseReservation(paymentId, now());
        order = repository.save(order);
        mailerClient.send(order.getUserId(), "Pedido " + order.getPublicId() + " cancelado",
                "Não foi possível garantir os assentos " + order.getSeats() + " de " + order.getMovieTitle()
                        + " depois do pagamento.\nO valor pago será estornado.\n");
        return refund(order);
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

    /** Refund requested and not done yet: asks CINEGATE-PAYMENT; a failure is retried by the reconciliation. */
    public OrderEntity refund(OrderEntity order) {
        if (!order.isRefundPending()) {
            return order;
        }
        try {
            paymentClient.refund(order.getPaymentId());
        } catch (ApiException e) {
            log.warn("Order " + order.getPublicId() + ": refund of payment " + order.getPaymentId() + " failed ("
                    + e.getMessage() + "); the reconciliation retries");
            return order;
        }
        order.refunded(now());
        log.info("Order " + order.getPublicId() + ": payment " + order.getPaymentId() + " refunded");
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
                .append("Total: R$ ").append(order.getTotal().amount().toPlainString()).append("\n")
                .append("Nota: ").append(order.getInvoiceNumber()).append("\n");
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
