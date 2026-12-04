package com.huntercodexs.cinegate.partnersimulator.event;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publishes partner events only after the transaction that produced them commits (a rolled back change is never
 * announced to the platform). Outside a transaction the event is published immediately.
 */
@Component
public class PartnerEvents {

    @Autowired
    PlatformNotifier notifier;

    public void publishAfterCommit(PartnerEvent event) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            notifier.publish(event);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
            @Override
            public void afterCommit() {
                notifier.publish(event);
            }
        });
    }
}
