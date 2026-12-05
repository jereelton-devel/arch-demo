package com.huntercodexs.cinegate.payment.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-PAYMENT error codes (6000-6099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 6000, "Invalid data, please check the request"),
    PAYMENT_NOT_FOUND(HttpStatus.NOT_FOUND, 6001, "Payment not found"),
    ORDER_ALREADY_PAID(HttpStatus.CONFLICT, 6002, "The order already has an approved or pending payment"),
    CARD_TOKEN_REQUIRED(HttpStatus.BAD_REQUEST, 6003, "cardToken is required for CREDIT_CARD payments"),
    NOT_REFUNDABLE(HttpStatus.CONFLICT, 6004, "Only an approved payment can be refunded"),
    NOT_PENDING(HttpStatus.CONFLICT, 6005, "The payment is not pending"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 6099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
