package com.huntercodexs.cinegate.partnerintegration.job;

import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyZeroInteractions;
import static org.mockito.Mockito.when;

/**
 * Lock of the scheduled jobs among the replicas (spec 018, R5): SQL on the table scheduled_locks with the database
 * clock, taken by one replica, skipped on any database failure.
 */
public class JobLockTest {

    private JobLock lock;

    @Before
    public void setUp() {
        lock = new JobLock();
        lock.jdbc = mock(JdbcTemplate.class);
        lock.ttlSeconds = 300;
        lock.minHoldSeconds = 50;
    }

    @Test
    public void takesTheFreeLockWithTheDatabaseClock() {
        when(lock.jdbc.update(JobLock.ACQUIRE, 300L, lock.instance, "job")).thenReturn(1);

        assertTrue(lock.tryLock("job"));

        verify(lock.jdbc).update(JobLock.CREATE, "job");
        verify(lock.jdbc).update(JobLock.ACQUIRE, 300L, lock.instance, "job");
        assertTrue(JobLock.ACQUIRE.contains("lockedUntil <= UTC_TIMESTAMP(3)"));
        assertTrue(JobLock.CREATE.startsWith("INSERT IGNORE"));
    }

    @Test
    public void lockHeldByAnotherReplicaSkipsTheRound() {
        when(lock.jdbc.update(JobLock.ACQUIRE, 300L, lock.instance, "job")).thenReturn(0);
        assertFalse(lock.tryLock("job"));
    }

    @Test
    public void databaseFailureSkipsTheRound() {
        when(lock.jdbc.update(anyString(), any(Object[].class)))
                .thenThrow(new DataAccessResourceFailureException("down"));
        assertFalse(lock.tryLock("job"));
    }

    @Test
    public void unlockKeepsTheMinimumHoldAndOnlyForThisReplica() {
        lock.unlock("job");
        verify(lock.jdbc).update(JobLock.RELEASE, 50L, "job", lock.instance);
        assertTrue(JobLock.RELEASE.contains("GREATEST(UTC_TIMESTAMP(3), TIMESTAMPADD(SECOND, ?, lockedAt))"));
        assertTrue(JobLock.RELEASE.contains("lockedBy = ?"));
    }

    @Test
    public void unlockFailureIsOnlyLogged() {
        doThrow(new DataAccessResourceFailureException("down")).when(lock.jdbc)
                .update(JobLock.RELEASE, 50L, "job", lock.instance);
        lock.unlock("job");
    }

    @Test
    public void disabledLockAlwaysRunsWithoutTheDatabase() {
        lock.enabled = false;
        assertTrue(lock.tryLock("job"));
        lock.unlock("job");
        verifyZeroInteractions(lock.jdbc);
    }

    @Test
    public void eachInstanceIsADifferentHolder() {
        assertEquals(lock.instance.substring(0, lock.instance.indexOf('/')),
                new JobLock().instance.substring(0, lock.instance.indexOf('/')));
        assertFalse(lock.instance.equals(new JobLock().instance));
    }
}
