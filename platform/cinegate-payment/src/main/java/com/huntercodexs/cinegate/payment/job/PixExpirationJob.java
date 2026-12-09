package com.huntercodexs.cinegate.payment.job;

import com.huntercodexs.cinegate.payment.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.payment.service.PaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expires the pending PIX whose QR code can no longer be paid and notifies CINEGATE-ORDER (EXPIRED). One failure does
 * not stop the others; a concurrent settlement wins (optimistic lock) and this one is skipped.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "payment.pix.expiration-job.enabled", havingValue = "true", matchIfMissing = true)
public class PixExpirationJob {

    @Autowired
    PaymentService service;

    @Scheduled(fixedDelayString = "${payment.pix.expiration-job.interval-ms:30000}",
            initialDelayString = "${payment.pix.expiration-job.interval-ms:30000}")
    public void run() {
        /*each round is a new transaction with its own correlation id (spec 040)*/
        CorrelationId.runAsNew(this::runRound);
    }

    void runRound() {
        for (Long id : service.duePixIds()) {
            try {
                service.expirePix(id);
            } catch (RuntimeException e) {
                log.warn("PIX " + id + " not expired: " + e.getMessage());
            }
        }
    }
}
