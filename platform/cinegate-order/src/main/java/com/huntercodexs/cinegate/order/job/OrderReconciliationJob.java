package com.huntercodexs.cinegate.order.job;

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
 *   <li>refunds requested and not done: asks the partner again (idempotent).</li>
 * </ol>
 * One failing order does not stop the others; it is tried again in the next run.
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

    @Scheduled(initialDelayString = "${order.reconcile-interval-ms:60000}",
            fixedDelayString = "${order.reconcile-interval-ms:60000}")
    public void run() {
        int changed = reconcile();
        if (changed > 0) {
            log.info("Reconciliation: " + changed + " order(s) changed");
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
