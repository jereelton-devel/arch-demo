package com.huntercodexs.cinegate.shortener.job;

import com.huntercodexs.cinegate.shortener.config.correlation.CorrelationId;
import com.huntercodexs.cinegate.shortener.service.ShortLinkService;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ExpiredLinkPurgeJobTest {

    private ExpiredLinkPurgeJob job;

    @Before
    public void setUp() {
        job = new ExpiredLinkPurgeJob();
        job.service = mock(ShortLinkService.class);
        job.jobLock = mock(JobLock.class);
    }

    @Test
    public void purgesWithTheLockAndANewCorrelationId() {
        when(job.jobLock.tryLock(ExpiredLinkPurgeJob.LOCK)).thenReturn(true);
        AtomicReference<String> id = new AtomicReference<>();
        doAnswer(i -> {
            id.set(CorrelationId.current());
            return 3;
        }).when(job.service).purgeExpired();

        job.run();

        verify(job.service).purgeExpired();
        verify(job.jobLock).unlock(ExpiredLinkPurgeJob.LOCK);
        assertNotNull(id.get());
        assertNull(CorrelationId.current());
    }

    @Test
    public void skipsTheRoundWithoutTheLock() {
        when(job.jobLock.tryLock(ExpiredLinkPurgeJob.LOCK)).thenReturn(false);
        job.run();
        verify(job.service, never()).purgeExpired();
        verify(job.jobLock, never()).unlock(ExpiredLinkPurgeJob.LOCK);
    }

    @Test
    public void failureIsLoggedAndTheLockFreed() {
        when(job.jobLock.tryLock(ExpiredLinkPurgeJob.LOCK)).thenReturn(true);
        when(job.service.purgeExpired()).thenThrow(new IllegalStateException("database down"));
        job.run();
        verify(job.jobLock).unlock(ExpiredLinkPurgeJob.LOCK);
    }
}
