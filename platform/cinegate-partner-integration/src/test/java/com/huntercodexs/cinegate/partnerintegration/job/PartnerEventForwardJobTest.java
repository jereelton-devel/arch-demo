package com.huntercodexs.cinegate.partnerintegration.job;

import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.PartnerEventStatus;
import com.huntercodexs.cinegate.partnerintegration.event.PartnerEventForwarder;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class PartnerEventForwardJobTest {

    @Test
    public void retriesOldPendingEventsAndSurvivesFailures() {
        PartnerEventForwardJob job = new PartnerEventForwardJob();
        job.repository = mock(PartnerEventRepository.class);
        job.forwarder = mock(PartnerEventForwarder.class);
        job.clock = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
        job.minAgeSeconds = 30;
        job.jobLock = mock(JobLock.class);
        when(job.jobLock.tryLock(PartnerEventForwardJob.LOCK)).thenReturn(true);
        PartnerEventEntity first = mock(PartnerEventEntity.class);
        PartnerEventEntity second = mock(PartnerEventEntity.class);
        when(first.getId()).thenReturn(1L);
        when(second.getId()).thenReturn(2L);
        when(job.repository.findTop50ByStatusAndReceivedAtBeforeOrderByIdAsc(PartnerEventStatus.PENDING,
                LocalDateTime.of(2026, 12, 3, 11, 59, 30))).thenReturn(Arrays.asList(first, second));
        when(job.forwarder.forward(1L)).thenThrow(new IllegalStateException("boom"));

        job.run();

        verify(job.forwarder).forward(1L);
        verify(job.forwarder).forward(2L);
    }

    /*spec 018, R5: only the replica with the lock runs the round, and frees it even after a failure*/
    @Test
    public void runsOnlyWithTheLockAndFreesIt() {
        PartnerEventForwardJob job = new PartnerEventForwardJob();
        job.repository = mock(PartnerEventRepository.class);
        job.forwarder = mock(PartnerEventForwarder.class);
        job.clock = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
        job.jobLock = mock(JobLock.class);

        job.run();
        verifyZeroInteractions(job.repository);
        verify(job.jobLock, never()).unlock(any());

        when(job.jobLock.tryLock(PartnerEventForwardJob.LOCK)).thenReturn(true);
        when(job.repository.findTop50ByStatusAndReceivedAtBeforeOrderByIdAsc(any(), any()))
                .thenThrow(new IllegalStateException("database down"));
        try {
            job.run();
        } catch (IllegalStateException expected) {
            // the round fails; the lock is freed anyway
        }
        verify(job.jobLock).unlock(PartnerEventForwardJob.LOCK);
    }
}
