package com.huntercodexs.archdemo.partnersimulator.event;

import org.junit.After;
import org.junit.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;

import static org.mockito.Mockito.*;

public class PartnerEventsTest {

    @After
    public void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    public void insideTransactionPublishesOnlyAfterCommit() {
        PartnerEvents events = new PartnerEvents();
        events.notifier = mock(PlatformNotifier.class);
        PartnerEvent event = PartnerEvent.showtimeCanceled(Instant.now(), 1L);
        TransactionSynchronizationManager.initSynchronization();

        events.publishAfterCommit(event);
        verifyZeroInteractions(events.notifier);

        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        verify(events.notifier).publish(event);
    }

    @Test
    public void rollbackPublishesNothing() {
        PartnerEvents events = new PartnerEvents();
        events.notifier = mock(PlatformNotifier.class);
        TransactionSynchronizationManager.initSynchronization();

        events.publishAfterCommit(PartnerEvent.showtimeCanceled(Instant.now(), 1L));
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
        }
        verifyZeroInteractions(events.notifier);
    }

    @Test
    public void outsideTransactionPublishesImmediately() {
        PartnerEvents events = new PartnerEvents();
        events.notifier = mock(PlatformNotifier.class);
        PartnerEvent event = PartnerEvent.showtimeCanceled(Instant.now(), 1L);
        events.publishAfterCommit(event);
        verify(events.notifier).publish(event);
    }
}
