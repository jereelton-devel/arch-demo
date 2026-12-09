package com.huntercodexs.cinegate.shortener.job;

import com.huntercodexs.cinegate.shortener.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.shortener.service.ShortLinkService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes the expired short links (spec 041, R8), once per round among the replicas ({@link JobLock}, spec 018).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "shortener.purge-job.enabled", havingValue = "true", matchIfMissing = true)
public class ExpiredLinkPurgeJob {

    static final String LOCK = "short-link-purge";

    @Autowired
    ShortLinkService service;

    @Autowired
    JobLock jobLock;

    @Scheduled(fixedDelayString = "${shortener.purge-job.interval-ms:3600000}", initialDelay = 60000)
    public void run() {
        /*each round is a new transaction with its own correlation id (spec 040)*/
        CorrelationId.runAsNew(this::runRound);
    }

    void runRound() {
        if (!jobLock.tryLock(LOCK)) {
            return;
        }
        try {
            service.purgeExpired();
        } catch (RuntimeException e) {
            log.warn("Expired short links not purged: " + e.getMessage());
        } finally {
            jobLock.unlock(LOCK);
        }
    }
}
