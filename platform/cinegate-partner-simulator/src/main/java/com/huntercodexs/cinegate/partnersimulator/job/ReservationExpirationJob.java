package com.huntercodexs.cinegate.partnersimulator.job;

import com.huntercodexs.cinegate.partnersimulator.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expires reservations whose hold time is over (seats available again) and notifies the platform
 * (RESERVATION_EXPIRED). Each reservation is expired in its own transaction: one failure does not stop the others.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "partner.expiration-job.enabled", havingValue = "true", matchIfMissing = true)
public class ReservationExpirationJob {

    @Autowired
    ReservationService service;

    @Scheduled(fixedDelayString = "${partner.expiration-job.interval-ms:30000}",
            initialDelayString = "${partner.expiration-job.interval-ms:30000}")
    public void run() {
        /*each round is a new transaction with its own correlation id (spec 040)*/
        CorrelationId.runAsNew(this::runRound);
    }

    void runRound() {
        int expired = 0;
        for (String code : service.dueReservationCodes()) {
            try {
                if (service.expire(code)) {
                    expired++;
                }
            } catch (RuntimeException e) {
                log.warn("Reservation " + code + " not expired: " + e.getMessage());
            }
        }
        if (expired > 0) {
            log.info("Reservations expired: " + expired);
        }
    }
}
