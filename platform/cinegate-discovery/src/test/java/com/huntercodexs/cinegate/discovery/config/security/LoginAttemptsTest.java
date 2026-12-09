package com.huntercodexs.cinegate.discovery.config.security;

import org.junit.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Spec 039 (R5): lock after failed logins per user and address, with window and lock duration.
 */
public class LoginAttemptsTest {

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-08T12:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttempts attempts = new LoginAttempts(3, Duration.ofMinutes(15), Duration.ofMinutes(10), clock);

    private void fail(int times, String user, String address) {
        for (int i = 0; i < times; i++) {
            attempts.failed(user, address);
        }
    }

    @Test
    public void locksAfterTheMaximumOfFailures() {
        fail(2, "admin", "10.0.0.1");
        assertFalse(attempts.isLocked("admin", "10.0.0.1"));
        fail(1, "admin", "10.0.0.1");
        assertTrue(attempts.isLocked("admin", "10.0.0.1"));
    }

    @Test
    public void lockIsPerUserAndAddress() {
        fail(3, "admin", "10.0.0.1");
        assertFalse("same user from another address", attempts.isLocked("admin", "10.0.0.2"));
        assertFalse("another user from the same address", attempts.isLocked("machine", "10.0.0.1"));
    }

    @Test
    public void lockEndsAfterTheLockDurationAndStartsOverFromZero() {
        fail(3, "admin", "10.0.0.1");
        clock.advance(Duration.ofMinutes(9));
        assertTrue(attempts.isLocked("admin", "10.0.0.1"));
        clock.advance(Duration.ofMinutes(1));
        assertFalse(attempts.isLocked("admin", "10.0.0.1"));
        fail(1, "admin", "10.0.0.1");
        assertFalse("one failure after the lock does not lock again", attempts.isLocked("admin", "10.0.0.1"));
    }

    @Test
    public void failuresOutsideTheWindowDoNotAddUp() {
        fail(2, "admin", "10.0.0.1");
        clock.advance(Duration.ofMinutes(15));
        fail(2, "admin", "10.0.0.1");
        assertFalse(attempts.isLocked("admin", "10.0.0.1"));
    }

    @Test
    public void successClearsTheFailures() {
        fail(2, "admin", "10.0.0.1");
        attempts.succeeded("admin", "10.0.0.1");
        fail(2, "admin", "10.0.0.1");
        assertFalse(attempts.isLocked("admin", "10.0.0.1"));
    }

    @Test
    public void trackedKeysAreBounded() {
        for (int i = 0; i < LoginAttempts.MAX_TRACKED_KEYS + 10; i++) {
            attempts.failed("random-" + i, "10.0.0.1");
        }
        assertTrue(attempts.trackedKeys() <= LoginAttempts.MAX_TRACKED_KEYS);
    }

    @Test(expected = IllegalArgumentException.class)
    public void atLeastOneAttempt() {
        new LoginAttempts(0, Duration.ofMinutes(1), Duration.ofMinutes(1), clock);
    }

    @Test
    public void keyKeepsUserAndAddressApart() {
        assertEquals("admin|10.0.0.1", LoginAttempts.key("admin", "10.0.0.1"));
    }
}
