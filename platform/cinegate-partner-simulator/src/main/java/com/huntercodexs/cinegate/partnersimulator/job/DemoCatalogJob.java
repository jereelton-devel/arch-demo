package com.huntercodexs.cinegate.partnersimulator.job;

import com.huntercodexs.cinegate.partnersimulator.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.partnersimulator.config.demo.DemoDataLoader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Keeps the demo catalog alive (spec 036): when a cinema has no upcoming showtime of the demo movies left, a new day
 * of them is created, without restarting the simulator. Idempotent: a round finds the day created by the previous one.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "partner.demo.catalog-job.enabled", havingValue = "true", matchIfMissing = true)
public class DemoCatalogJob {

    @Autowired
    DemoDataLoader loader;

    @Scheduled(fixedDelayString = "${partner.demo.catalog-job.interval-ms:600000}",
            initialDelayString = "${partner.demo.catalog-job.interval-ms:600000}")
    public void run() {
        /*each round is a new transaction with its own correlation id (spec 040)*/
        CorrelationId.runAsNew(this::runRound);
    }

    void runRound() {
        try {
            loader.ensureUpcomingCatalog();
        } catch (RuntimeException e) {
            log.warn("Demo catalog not renewed: " + e.getMessage());
        }
    }
}
