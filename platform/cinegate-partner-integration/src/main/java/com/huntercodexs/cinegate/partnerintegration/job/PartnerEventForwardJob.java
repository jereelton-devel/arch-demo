package com.huntercodexs.cinegate.partnerintegration.job;

import com.huntercodexs.cinegate.partnerintegration.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.PartnerEventStatus;
import com.huntercodexs.cinegate.partnerintegration.event.PartnerEventForwarder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Retries the delivery to CINEGATE-ORDER of partner events still PENDING. Only events received some time ago are
 * picked, so the immediate (background) delivery is not raced. Only one replica runs a round ({@link JobLock},
 * spec 018, R5).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "partner.events.forward-job.enabled", havingValue = "true", matchIfMissing = true)
public class PartnerEventForwardJob {

    @Autowired
    PartnerEventRepository repository;

    @Autowired
    PartnerEventForwarder forwarder;

    @Autowired
    Clock clock;

    @Autowired
    JobLock jobLock;

    static final String LOCK = "partner-event-forward";

    @Value("${partner.events.forward-job.min-age-seconds:30}")
    long minAgeSeconds;

    @Scheduled(fixedDelayString = "${partner.events.forward-job.interval-ms:60000}",
            initialDelayString = "${partner.events.forward-job.interval-ms:60000}")
    public void run() {
        /*each round is a new transaction with its own correlation id (spec 040)*/
        CorrelationId.runAsNew(this::runRound);
    }

    void runRound() {
        if (!jobLock.tryLock(LOCK)) {
            return;
        }
        try {
            retry();
        } finally {
            jobLock.unlock(LOCK);
        }
    }

    void retry() {
        LocalDateTime receivedBefore = LocalDateTime.now(clock).minusSeconds(minAgeSeconds);
        for (PartnerEventEntity event
                : repository.findTop50ByStatusAndReceivedAtBeforeOrderByIdAsc(PartnerEventStatus.PENDING, receivedBefore)) {
            try {
                forwarder.forward(event.getId());
            } catch (RuntimeException e) {
                log.warn("Partner event " + event.getEventId() + " not retried: " + e.getMessage());
            }
        }
    }
}
