package com.huntercodexs.cinegate.partnersimulator.demo;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;

import java.util.regex.Pattern;

/**
 * Partner operations called by the platform that can receive an injected fault (spec 022), with the business
 * rejection each one answers in the REJECT mode.
 */
public enum FaultOperation {
    SHOWTIMES("GET", Pattern.compile("/showtimes/?"), ApiError.SHOWTIME_NOT_FOUND),
    SHOWTIME("GET", Pattern.compile("/showtimes/[0-9]+/?"), ApiError.SHOWTIME_NOT_FOUND),
    RESERVE("POST", Pattern.compile("/reservations/?"), ApiError.SEAT_UNAVAILABLE),
    CONFIRM("POST", Pattern.compile("/reservations/[A-Za-z0-9-]+/confirm/?"), ApiError.RESERVATION_EXPIRED),
    RELEASE("POST", Pattern.compile("/reservations/[A-Za-z0-9-]+/release/?"), ApiError.INVALID_RESERVATION_STATE),
    CHARGE("POST", Pattern.compile("/reservations/[A-Za-z0-9-]+/charge/?"), ApiError.CHARGE_NOT_ALLOWED),
    CHARGE_STATUS("GET", Pattern.compile("/reservations/[A-Za-z0-9-]+/charge/?"), ApiError.CHARGE_NOT_FOUND),
    CHARGE_REFUND("POST", Pattern.compile("/reservations/[A-Za-z0-9-]+/charge/refund/?"),
            ApiError.CHARGE_NOT_REFUNDABLE);

    private final String method;
    private final Pattern path;
    private final ApiError rejection;

    FaultOperation(String method, Pattern path, ApiError rejection) {
        this.method = method;
        this.path = path;
        this.rejection = rejection;
    }

    public ApiError rejection() {
        return rejection;
    }

    /** The operation of a request (path after the API prefix), or null when it is not one of them. */
    public static FaultOperation of(String method, String path) {
        for (FaultOperation operation : values()) {
            if (operation.method.equalsIgnoreCase(method) && operation.path.matcher(path).matches()) {
                return operation;
            }
        }
        return null;
    }
}
