package com.huntercodexs.cinegate.discovery.config.security;

import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spec 039 (R5): failed logins per user and source address. After maxFailedAttempts failures inside the window the
 * key is locked for lockDuration, even with the right password. The key is user + address (D4), so a wrong password
 * sent on purpose locks only its sender, never the registration of the services. In memory: the discovery is a single
 * instance and the counters start over on a restart.
 */
@Slf4j
public class LoginAttempts {

    /*Upper bound of tracked keys (random user names must not grow the map forever)*/
    static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxFailedAttempts;
    private final Duration failureWindow;
    private final Duration lockDuration;
    private final Clock clock;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public LoginAttempts(int maxFailedAttempts, Duration failureWindow, Duration lockDuration, Clock clock) {
        if (maxFailedAttempts < 1) {
            throw new IllegalArgumentException("maxFailedAttempts must be at least 1");
        }
        this.maxFailedAttempts = maxFailedAttempts;
        this.failureWindow = failureWindow;
        this.lockDuration = lockDuration;
        this.clock = clock;
    }

    static String key(String username, String address) {
        return String.valueOf(username) + "|" + String.valueOf(address);
    }

    public boolean isLocked(String username, String address) {
        Attempts current = attempts.get(key(username, address));
        return current != null && current.lockedUntil != null && clock.instant().isBefore(current.lockedUntil);
    }

    public void failed(String username, String address) {
        Instant now = clock.instant();
        if (attempts.size() >= MAX_TRACKED_KEYS) {
            purge(now);
        }
        attempts.compute(key(username, address), (key, current) -> {
            Attempts next = current == null || current.expired(now, failureWindow) ? new Attempts(now) : current;
            next.failures++;
            if (next.failures >= maxFailedAttempts) {
                next.lockedUntil = now.plus(lockDuration);
                log.warn("Login locked until {} after {} failed attempts: user={} address={}",
                        next.lockedUntil, next.failures, username, address);
            }
            return next;
        });
    }

    public void succeeded(String username, String address) {
        attempts.remove(key(username, address));
    }

    int trackedKeys() {
        return attempts.size();
    }

    private void purge(Instant now) {
        for (Iterator<Attempts> it = attempts.values().iterator(); it.hasNext(); ) {
            Attempts current = it.next();
            if (current.expired(now, failureWindow)) {
                it.remove();
            }
        }
        if (attempts.size() >= MAX_TRACKED_KEYS) {
            /*still full of live keys: drop them all rather than grow without limit*/
            log.warn("Too many tracked login keys ({}); counters cleared", attempts.size());
            attempts.clear();
        }
    }

    private static final class Attempts {
        private final Instant firstFailure;
        private int failures;
        private Instant lockedUntil;

        private Attempts(Instant firstFailure) {
            this.firstFailure = firstFailure;
        }

        /*a finished lock starts over from zero; without a lock, the counting window is over*/
        private boolean expired(Instant now, Duration window) {
            if (lockedUntil != null) {
                return !now.isBefore(lockedUntil);
            }
            return !now.isBefore(firstFailure.plus(window));
        }
    }
}
