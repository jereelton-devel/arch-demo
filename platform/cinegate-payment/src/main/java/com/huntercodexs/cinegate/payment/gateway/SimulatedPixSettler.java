package com.huntercodexs.cinegate.payment.gateway;

import com.huntercodexs.cinegate.payment.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.payment.service.PaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Part of the simulated acquirer: "the customer pays" every pending PIX {@code payment.simulator.pix-settle-seconds}
 * after it was created (the role of the acquirer webhook). 0 disables it: the PIX stays pending until the demo
 * endpoint simulate-pix or its expiration.
 */
@Slf4j
@Component
@ConditionalOnExpression("${payment.simulator.pix-settle-seconds:5} > 0")
public class SimulatedPixSettler {

    @Autowired
    PaymentService service;

    @Autowired
    Clock clock;

    @Value("${payment.simulator.pix-settle-seconds:5}")
    long settleSeconds;

    @Scheduled(fixedDelayString = "${payment.simulator.pix-settle-interval-ms:2000}")
    public void run() {
        /*each round is a new transaction with its own correlation id (spec 040)*/
        CorrelationId.runAsNew(this::runRound);
    }

    void runRound() {
        LocalDateTime createdBefore = LocalDateTime.now(clock).minusSeconds(settleSeconds);
        for (Long id : service.pendingPixIdsCreatedBefore(createdBefore)) {
            try {
                service.settlePix(id, true);
            } catch (RuntimeException e) {
                log.warn("Simulated PIX " + id + " not settled: " + e.getMessage());
            }
        }
    }
}
