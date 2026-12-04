package com.huntercodexs.archdemo.partnersimulator.domain;

/**
 * RESERVED -> CONFIRMED (seats sold), RESERVED -> RELEASED (seats available again) or RESERVED -> EXPIRED (hold time
 * over, seats available again). Repeating a final transition is a no-op (idempotent calls from the platform).
 */
public enum ReservationStatus {

    RESERVED, CONFIRMED, RELEASED, EXPIRED;

    public boolean canChangeTo(ReservationStatus target) {
        return this == RESERVED && target != RESERVED;
    }

    /** The seats of the reservation are back to AVAILABLE. */
    public boolean isReleased() {
        return this == RELEASED || this == EXPIRED;
    }
}
