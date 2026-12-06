package com.huntercodexs.cinegate.partnersimulator.demo;

import org.springframework.http.HttpStatus;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * An injected fault (spec 022): applied to the next {@code times} calls of the operation (null = until removed).
 */
public final class Fault {

    private static final long MAX_DELAY_MS = 60_000;

    private final FaultOperation operation;
    private final FaultMode mode;
    private final long delayMs;
    private final HttpStatus status;
    private final AtomicInteger remaining;

    private Fault(FaultOperation operation, FaultMode mode, long delayMs, HttpStatus status, Integer times) {
        if (operation == null || mode == null) {
            throw new IllegalArgumentException("operation and mode are required");
        }
        if (delayMs < 0 || delayMs > MAX_DELAY_MS) {
            throw new IllegalArgumentException("delayMs must be between 0 and " + MAX_DELAY_MS);
        }
        if (mode == FaultMode.DELAY && delayMs == 0) {
            throw new IllegalArgumentException("delayMs is required for DELAY");
        }
        if (status != null && !status.isError()) {
            throw new IllegalArgumentException("status must be 4xx or 5xx");
        }
        if (times != null && times < 1) {
            throw new IllegalArgumentException("times must be at least 1");
        }
        this.operation = operation;
        this.mode = mode;
        this.delayMs = delayMs;
        this.status = status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status;
        this.remaining = times == null ? null : new AtomicInteger(times);
    }

    public static Fault of(FaultOperation operation, FaultMode mode, Long delayMs, Integer status, Integer times) {
        HttpStatus httpStatus;
        try {
            httpStatus = status == null ? null : HttpStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unknown HTTP status: " + status);
        }
        return new Fault(operation, mode, delayMs == null ? 0 : delayMs, httpStatus, times);
    }

    /** Uses one of the remaining times; false when there is none left. */
    boolean consume() {
        return remaining == null || remaining.getAndDecrement() > 0;
    }

    boolean exhausted() {
        return remaining != null && remaining.get() <= 0;
    }

    public FaultOperation operation() {
        return operation;
    }

    public FaultMode mode() {
        return mode;
    }

    public long delayMs() {
        return delayMs;
    }

    public HttpStatus status() {
        return status;
    }

    /** Remaining times, or null when unlimited. */
    public Integer remaining() {
        return remaining == null ? null : Math.max(0, remaining.get());
    }
}
