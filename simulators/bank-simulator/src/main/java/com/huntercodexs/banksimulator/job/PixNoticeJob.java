package com.huntercodexs.banksimulator.job;

import com.huntercodexs.banksimulator.config.correlation.CorrelationId;
import com.huntercodexs.banksimulator.service.PixService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sends again the PIX notices the receiver did not answer (spec 042, R7). One replica per round (JobLock). */
@Slf4j
@Component
@ConditionalOnProperty(name = "bank.pix.notice-job.enabled", havingValue = "true", matchIfMissing = true)
public class PixNoticeJob {

    static final String NAME = "pix-notices";

    @Autowired
    PixService service;

    @Autowired
    JobLock lock;

    @Scheduled(fixedDelayString = "${bank.pix.notice-job.interval-ms:30000}",
            initialDelayString = "${bank.pix.notice-job.interval-ms:30000}")
    public void run() {
        CorrelationId.runAsNew(() -> {
            if (!lock.tryLock(NAME)) {
                return;
            }
            try {
                int sent = service.retryNotices();
                if (sent > 0) {
                    log.info("PIX notices sent again: " + sent);
                }
            } finally {
                lock.unlock(NAME);
            }
        });
    }
}
