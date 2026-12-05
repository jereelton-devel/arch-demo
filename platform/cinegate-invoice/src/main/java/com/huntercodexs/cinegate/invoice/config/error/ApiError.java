package com.huntercodexs.cinegate.invoice.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-INVOICE error codes (7000-7099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 7000, "Invalid data, please check the request"),
    INVOICE_NOT_FOUND(HttpStatus.NOT_FOUND, 7001, "Invoice not found"),
    INVOICE_ALREADY_ISSUED(HttpStatus.CONFLICT, 7002, "The order already has an invoice"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 7099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
