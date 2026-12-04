package com.huntercodexs.cinegate.partnersimulator.domain;

/**
 * AVAILABLE -> RESERVED -> SOLD, or RESERVED -> AVAILABLE when the reservation is released.
 */
public enum SeatStatus {

    AVAILABLE, RESERVED, SOLD;

    public boolean canChangeTo(SeatStatus target) {
        switch (this) {
            case AVAILABLE:
                return target == RESERVED;
            case RESERVED:
                return target == SOLD || target == AVAILABLE;
            default:
                return false;
        }
    }
}
