package com.huntercodexs.cinegate.partnersimulator.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-PARTNER-SIMULATOR error codes (9000-9099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 9000, "Invalid data, please check the request"),
    SHOWTIME_NOT_FOUND(HttpStatus.NOT_FOUND, 9001, "Showtime not found"),
    SEAT_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 9002, "Seat not found in the showtime room"),
    SEAT_UNAVAILABLE(HttpStatus.CONFLICT, 9003, "Seat unavailable"),
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, 9004, "Reservation not found"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, 9005, "Invalid or missing X-Api-Key"),
    INVALID_RESERVATION_STATE(HttpStatus.CONFLICT, 9006, "The reservation does not allow this operation"),
    RESERVATION_EXPIRED(HttpStatus.CONFLICT, 9007, "The reservation hold time is over"),
    IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT, 9008, "Idempotency-Key already used for another reservation"),
    SHOWTIME_CANCELED(HttpStatus.CONFLICT, 9009, "The showtime was canceled"),
    DEMO_CONTROLS_DISABLED(HttpStatus.FORBIDDEN, 9010, "Demo controls are disabled"),
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, 9011, "Event not found among the recent events"),
    INJECTED_FAULT(HttpStatus.INTERNAL_SERVER_ERROR, 9012, "Injected fault (demo controls)"),
    CHARGE_NOT_FOUND(HttpStatus.NOT_FOUND, 9013, "Charge not found"),
    CHARGE_NOT_ALLOWED(HttpStatus.CONFLICT, 9014, "The reservation cannot be charged (not held or hold time over)"),
    CHARGE_NOT_REFUNDABLE(HttpStatus.CONFLICT, 9015, "Only a paid charge can be refunded"),
    CHARGE_EXPIRED(HttpStatus.CONFLICT, 9016, "The charge expired with the reservation"),
    CHARGE_NOT_PENDING(HttpStatus.CONFLICT, 9017, "The charge is no longer waiting for the payment"),
    CHARGE_NOT_PAID(HttpStatus.CONFLICT, 9018, "The charge is not paid"),
    INVALID_CARD(HttpStatus.BAD_REQUEST, 9019, "Invalid card data"),
    PAYMENT_METHOD_MISMATCH(HttpStatus.CONFLICT, 9020, "The charge is paid with another payment method"),
    PIX_CODE_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY, 9021, "The PIX code does not match a charge"),
    INVALID_MEDIA_URL(HttpStatus.BAD_REQUEST, 9022, "Invalid media URL (absolute http or https, at most 500 characters)"),
    INVALID_MOVIE_DETAILS(HttpStatus.BAD_REQUEST, 9023, "Invalid movie details (see the limits of each field)"),
    PIX_AMOUNT_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY, 9024, "The amount paid is not the amount of the charge"),
    INVALID_BANK_SIGNATURE(HttpStatus.UNAUTHORIZED, 9025, "Invalid or expired signature of the bank notice"),
    CARD_ISSUER_UNAVAILABLE(HttpStatus.BAD_GATEWAY, 9026, "The bank of the card did not answer, try again later"),
    DEBIT_DECLINED(HttpStatus.UNPROCESSABLE_ENTITY, 9027, "Debit card declined"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 9099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
