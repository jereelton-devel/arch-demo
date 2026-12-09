package com.huntercodexs.cinegate.order.job;

import com.huntercodexs.cinegate.order.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.order.client.PartnerIntegrationClient;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.OrderStatus;
import com.huntercodexs.cinegate.order.domain.PartnerCharge;
import com.huntercodexs.cinegate.order.service.OrderEventService;
import com.huntercodexs.cinegate.order.service.OrderSettlement;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.function.Function;

/**
 * Reconciliation (specs 003 and 026), with the internal account (no user request):
 * <ol>
 *   <li>RESERVED/CONFIRMED orders whose reservation ended: release (idempotent) and CANCELED(EXPIRED);</li>
 *   <li>PAYMENT_PENDING orders quiet for longer than the charge tolerance: reads the charge in the partner (recovers a
 *   lost event); still pending after the reservation end + tolerance: CANCELED(EXPIRED) (a late payment is
 *   refunded);</li>
 *   <li>refunds requested and not done: asks the partner again (idempotent);</li>
 *   <li>PAID orders whose tickets e-mail failed: sends it again, up to the attempt limit (spec 018, R2);</li>
 *   <li>paid orders without the partner invoice, and refunded ones whose invoice was not canceled: reads the charge
 *   in the partner; past the maximum wait, marks the invoice overdue (spec 018, R3/R4).</li>
 * </ol>
 * One failing order does not stop the others; it is tried again in the next run. Only one replica runs a round
 * ({@link JobLock}, spec 018, R5).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "order.reconcile.enabled", havingValue = "true", matchIfMissing = true)
public class OrderReconciliationJob {

    @Autowired
    OrderRepository repository;

    @Autowired
    OrderSettlement settlement;

    @Autowired
    OrderEventService events;

    @Autowired
    PartnerIntegrationClient partnerClient;

    @Autowired
    JobLock jobLock;

    static final String LOCK = "order-reconciliation";

    @Value("${order.tickets-mail.retry-after-seconds:60}")
    long ticketsMailRetryAfterSeconds = 60;

    @Value("${order.invoice.check-after-seconds:300}")
    long invoiceCheckAfterSeconds = 300;

    @Value("${order.invoice.check-interval-seconds:600}")
    long invoiceCheckIntervalSeconds = 600;

    @Value("${order.invoice.max-wait-seconds:86400}")
    long invoiceMaxWaitSeconds = 86400;

    @Scheduled(initialDelayString = "${order.reconcile-interval-ms:60000}",
            fixedDelayString = "${order.reconcile-interval-ms:60000}")
    public void run() {
        /*each round is a new transaction with its own correlation id (spec 040)*/
        CorrelationId.runAsNew(this::runRound);
    }

    void runRound() {
        if (!jobLock.tryLock(LOCK)) {
            return;
        }
        try {
            int changed = reconcile();
            if (changed > 0) {
                log.info("Reconciliation: " + changed + " order(s) changed");
            }
        } finally {
            jobLock.unlock(LOCK);
        }
    }

    public int reconcile() {
        LocalDateTime now = settlement.now();
        int changed = 0;
        for (OrderEntity order : repository.findByStatusInAndExpiresAtLessThanEqual(
                Arrays.asList(OrderStatus.RESERVED, OrderStatus.CONFIRMED), now)) {
            changed += safely(order, settlement::expire);
        }
        LocalDateTime quietSince = now.minusSeconds(settlement.chargeGraceSeconds());
        for (OrderEntity order : repository.findByStatusAndUpdatedAtLessThanEqual(OrderStatus.PAYMENT_PENDING, quietSince)) {
            changed += safely(order, this::pendingCharge);
        }
        for (OrderEntity order : repository.findByRefundRequestedAtIsNotNullAndRefundedAtIsNull()) {
            changed += safely(order, settlement::refund);
        }
        for (OrderEntity order : repository
                .findByStatusAndTicketsSentFalseAndTicketsMailAttemptsLessThanAndUpdatedAtLessThanEqual(
                        OrderStatus.PAID, settlement.ticketsMailMaxAttempts(),
                        now.minusSeconds(ticketsMailRetryAfterSeconds))) {
            changed += safelyCount(order, () -> settlement.completePaid(order).isTicketsSent());
        }
        for (OrderEntity order : repository.findInvoicePending(OrderStatus.PAID,
                now.minusSeconds(invoiceCheckAfterSeconds), now.minusSeconds(invoiceCheckIntervalSeconds))) {
            changed += safelyCount(order, () -> invoice(order, now));
        }
        return changed;
    }

    /*spec 018 (R3/R4): the invoice (or its cancellation) told by the partner when the event was lost*/
    private boolean invoice(OrderEntity order, LocalDateTime now) {
        boolean changed = false;
        order.invoiceChecked(now);
        try {
            PartnerCharge charge = partnerClient.charge(order.getPartnerId(), order.getReservationCode());
            if (order.isCharge(charge.getChargeId())) {
                if (order.attachInvoice(charge.getInvoiceNumber(), now)) {
                    log.info("Order " + order.getPublicId() + ": invoice " + charge.getInvoiceNumber()
                            + " recovered by reconciliation");
                    changed = true;
                }
                if (charge.getInvoiceCanceledAt() != null
                        && order.cancelInvoice(charge.getInvoiceNumber(), charge.getInvoiceCanceledAt(), now)) {
                    log.info("Order " + order.getPublicId() + ": invoice cancellation recovered by reconciliation");
                    changed = true;
                }
            }
        } catch (ApiException e) {
            log.warn("Order " + order.getPublicId() + ": charge not read for the invoice (" + e.getMessage() + ")");
        }
        LocalDateTime since = order.invoiceWaitSince();
        if (order.isInvoicePending() && since != null && !now.isBefore(since.plusSeconds(invoiceMaxWaitSeconds))
                && order.markInvoiceOverdue(now)) {
            log.warn("Order " + order.getPublicId() + ": " + (order.getInvoiceNumber() == null
                    ? "invoice of the partner" : "cancellation of the invoice " + order.getInvoiceNumber())
                    + " overdue; not looked up anymore");
            changed = true;
        }
        repository.save(order);
        return changed;
    }

    /*spec 026: a charge without event is read in the partner; still pending after the tolerance = expired*/
    private OrderEntity pendingCharge(OrderEntity order) {
        PartnerCharge charge;
        try {
            charge = partnerClient.charge(order.getPartnerId(), order.getReservationCode());
        } catch (ApiException e) {
            if (e.getErrorCode() == ApiError.CHARGE_NOT_FOUND.getErrorCode() && settlement.isPastGrace(order)) {
                return settlement.expire(order);
            }
            throw e;
        }
        if (charge.getStatus() == PartnerCharge.Status.PENDING) {
            return settlement.isPastGrace(order) ? settlement.expire(order) : order;
        }
        log.info("Order " + order.getPublicId() + ": charge " + charge.getStatus() + " recovered by reconciliation");
        return events.applyCharge(order, charge);
    }

    private static int safelyCount(OrderEntity order, java.util.function.BooleanSupplier step) {
        try {
            return step.getAsBoolean() ? 1 : 0;
        } catch (RuntimeException e) {
            log.warn("Reconciliation of order " + order.getPublicId() + " failed: " + e.getMessage());
            return 0;
        }
    }

    private static int safely(OrderEntity order, Function<OrderEntity, OrderEntity> step) {
        OrderStatus before = order.getStatus();
        boolean refundBefore = order.isRefundPending();
        try {
            OrderEntity after = step.apply(order);
            return after.getStatus() != before || after.isRefundPending() != refundBefore ? 1 : 0;
        } catch (RuntimeException e) {
            log.warn("Reconciliation of order " + order.getPublicId() + " failed: " + e.getMessage());
            return 0;
        }
    }
}
