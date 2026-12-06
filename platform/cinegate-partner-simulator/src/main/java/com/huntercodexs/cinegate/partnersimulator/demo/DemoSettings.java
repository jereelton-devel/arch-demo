package com.huntercodexs.cinegate.partnersimulator.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Settings changed at runtime by the demo controls (spec 022), in memory. holdSeconds null = partner.hold-minutes.
 */
@Component
public class DemoSettings {

    static final long MAX_HOLD_SECONDS = 3600;

    private final Duration defaultHold;
    private volatile Long holdSeconds;

    public DemoSettings(@Value("${partner.hold-minutes:10}") long holdMinutes) {
        this.defaultHold = Duration.ofMinutes(holdMinutes);
    }

    /** Hold time of new reservations. */
    public Duration hold() {
        Long seconds = holdSeconds;
        return seconds == null ? defaultHold : Duration.ofSeconds(seconds);
    }

    public Long holdSeconds() {
        return holdSeconds;
    }

    public void holdSeconds(Long seconds) {
        if (seconds != null && (seconds < 1 || seconds > MAX_HOLD_SECONDS)) {
            throw new IllegalArgumentException("holdSeconds must be between 1 and " + MAX_HOLD_SECONDS);
        }
        this.holdSeconds = seconds;
    }
}
