package com.huntercodexs.banksimulator.job;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.UUID;

/**
 * Lock of the scheduled jobs among the replicas (copy of the JobLock of the CineGate services, spec 018), on the
 * table {@code scheduled_locks}
 * of the service database. The time is always the database clock ({@code UTC_TIMESTAMP(3)}), so replicas with
 * different clocks agree. Only the replica that holds the lock runs the round:
 * <ul>
 *   <li>{@link #tryLock}: creates the row once and takes it when free ({@code lockedUntil} in the past), for at most
 *   {@code ttl-seconds} (a replica that dies holding the lock frees it at the end of the ttl);</li>
 *   <li>{@link #unlock}: frees it, but not before {@code min-hold-seconds} after it was taken, so the other replicas
 *   do not run the same round again right after.</li>
 * </ul>
 * Any database failure skips the round (never runs without the lock). Copy of the same class in each service with
 * jobs (no shared library).
 */
@Slf4j
@Component
public class JobLock {

    static final String CREATE = "INSERT IGNORE INTO scheduled_locks (name, lockedUntil, lockedAt, lockedBy)"
            + " VALUES (?, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3), '')";
    static final String ACQUIRE = "UPDATE scheduled_locks SET lockedUntil = TIMESTAMPADD(SECOND, ?, UTC_TIMESTAMP(3)),"
            + " lockedAt = UTC_TIMESTAMP(3), lockedBy = ? WHERE name = ? AND lockedUntil <= UTC_TIMESTAMP(3)";
    static final String RELEASE = "UPDATE scheduled_locks"
            + " SET lockedUntil = GREATEST(UTC_TIMESTAMP(3), TIMESTAMPADD(SECOND, ?, lockedAt))"
            + " WHERE name = ? AND lockedBy = ?";

    @Autowired
    JdbcTemplate jdbc;

    @Value("${bank.job-lock.enabled:true}")
    boolean enabled = true;

    @Value("${bank.job-lock.ttl-seconds:300}")
    long ttlSeconds = 300;

    @Value("${bank.job-lock.min-hold-seconds:50}")
    long minHoldSeconds = 50;

    /*this replica: host + random id (two JVMs on the same host are different holders)*/
    final String instance = host() + "/" + UUID.randomUUID().toString().substring(0, 8);

    /** Takes the lock of the job; false = another replica holds it, or the database failed (skip the round). */
    public boolean tryLock(String name) {
        if (!enabled) {
            return true;
        }
        try {
            jdbc.update(CREATE, name);
            boolean taken = jdbc.update(ACQUIRE, ttlSeconds, instance, name) == 1;
            if (!taken) {
                log.debug("Job " + name + ": held by another replica; round skipped");
            }
            return taken;
        } catch (DataAccessException e) {
            log.warn("Job " + name + ": lock not available (" + e.getMessage() + "); round skipped");
            return false;
        }
    }

    /** Frees the lock of the job taken by this replica (after the minimum hold). A failure is only logged. */
    public void unlock(String name) {
        if (!enabled) {
            return;
        }
        try {
            jdbc.update(RELEASE, minHoldSeconds, name, instance);
        } catch (DataAccessException e) {
            log.warn("Job " + name + ": lock not freed (" + e.getMessage() + "); it ends with the ttl");
        }
    }

    private static String host() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown-host";
        }
    }
}
