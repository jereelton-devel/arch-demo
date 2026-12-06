package com.huntercodexs.cinegate.partnerintegration.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-PARTNER-INTEGRATION error codes (8000-8099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 8000, "Invalid data, please check the request"),
    PARTNER_NOT_FOUND(HttpStatus.NOT_FOUND, 8001, "Partner not found"),
    SHOWTIME_NOT_FOUND(HttpStatus.NOT_FOUND, 8002, "Showtime not found"),
    SEAT_UNAVAILABLE(HttpStatus.CONFLICT, 8003, "Seat unavailable"),
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, 8004, "Reservation not found"),
    INVALID_RESERVATION_STATE(HttpStatus.CONFLICT, 8005, "The reservation does not allow this operation"),
    SEAT_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 8006, "Seat not found in the showtime room"),
    PARTNER_FAIL(HttpStatus.BAD_GATEWAY, 8007, "Partner system request failed"),
    PARTNER_FORBIDDEN(HttpStatus.FORBIDDEN, 8008, "Partner credentials only reach the partner's own data (read only)"),
    INVALID_EVENT(HttpStatus.BAD_REQUEST, 8009, "Invalid partner event"),
    INVALID_SIGNATURE(HttpStatus.UNAUTHORIZED, 8010, "Missing or invalid event signature"),
    TIMESTAMP_OUT_OF_WINDOW(HttpStatus.UNAUTHORIZED, 8011, "Event timestamp out of the accepted window"),
    INVOICE_NOT_FOUND(HttpStatus.NOT_FOUND, 8012, "Invoice not found"),
    INVOICE_SERVICE_FAIL(HttpStatus.BAD_GATEWAY, 8013, "CINEGATE-INVOICE request failed"),
    CHARGE_NOT_FOUND(HttpStatus.NOT_FOUND, 8014, "Charge not found"),
    CHARGE_NOT_ALLOWED(HttpStatus.CONFLICT, 8015, "The reservation cannot be charged (not held or hold time over)"),
    CHARGE_NOT_REFUNDABLE(HttpStatus.CONFLICT, 8016, "Only a paid charge can be refunded"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 8099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
