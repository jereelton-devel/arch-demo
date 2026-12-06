package com.huntercodexs.cinegate.authorizator.customer.model;

import org.junit.Test;

import java.time.LocalDateTime;

import static org.junit.Assert.*;

public class CustomerCredentialEntityTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 10, 0, 0, 500);

    private CustomerCredentialEntity pending() {
        return CustomerCredentialEntity.pending("00000000-0000-4000-8000-000000000042", " Maria@Example.COM ", "hash", NOW);
    }

    @Test
    public void pendingCredentialNormalizesEmailAndTruncatesTime() {
        CustomerCredentialEntity entity = pending();

        assertEquals("maria@example.com", entity.getEmail());
        assertEquals(CustomerStatus.PENDING_VERIFICATION, entity.getStatus());
        assertEquals(0, entity.getCreatedAt().getNano());
        assertEquals("customer:00000000-0000-4000-8000-000000000042", entity.principal());
        assertFalse(entity.isActive());
    }

    @Test
    public void activateIsIdempotent() {
        CustomerCredentialEntity entity = pending();
        entity.activate(NOW.plusMinutes(5));
        LocalDateTime updated = entity.getUpdatedAt();

        entity.activate(NOW.plusMinutes(10));

        assertTrue(entity.isActive());
        assertEquals(updated, entity.getUpdatedAt());
    }

    @Test
    public void locksAfterMaxFailuresAndRestartsCounter() {
        CustomerCredentialEntity entity = pending();
        for (int i = 0; i < 4; i++) {
            entity.registerFailure(NOW, 5, 15);
        }
        assertFalse(entity.isLocked(NOW));
        assertEquals(4, entity.getFailedAttempts());

        entity.registerFailure(NOW, 5, 15);

        assertTrue(entity.isLocked(NOW.plusMinutes(14)));
        assertFalse(entity.isLocked(NOW.plusMinutes(15)));
        assertEquals(0, entity.getFailedAttempts());
    }

    @Test
    public void successClearsFailuresAndLock() {
        CustomerCredentialEntity entity = pending();
        entity.registerFailure(NOW, 1, 15);

        entity.registerSuccess(NOW.plusMinutes(20));

        assertNull(entity.getLockedUntil());
        assertEquals(0, entity.getFailedAttempts());
    }
}
