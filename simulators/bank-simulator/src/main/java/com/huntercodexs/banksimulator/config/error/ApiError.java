package com.huntercodexs.banksimulator.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * BANK-SIMULATOR error codes (14000-14099, spec 042).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 14000, "Invalid data, please check the request"),
    INVALID_LOGIN(HttpStatus.UNAUTHORIZED, 14001, "Invalid branch, account or password"),
    ACCOUNT_LOCKED(HttpStatus.LOCKED, 14002, "Account locked after wrong passwords, try again later"),
    INVALID_SESSION(HttpStatus.UNAUTHORIZED, 14003, "Session missing, invalid or expired, please log in again"),
    INVALID_AMOUNT(HttpStatus.BAD_REQUEST, 14004, "Invalid amount"),
    UNKNOWN_PIX_CODE(HttpStatus.UNPROCESSABLE_ENTITY, 14010, "Unknown PIX code"),
    PIX_NOT_PAYABLE(HttpStatus.CONFLICT, 14011, "The PIX charge expired or is no longer waiting for a payment"),
    RECEIVER_UNAVAILABLE(HttpStatus.BAD_GATEWAY, 14012, "The receiver of the PIX did not answer, try again later"),
    INSUFFICIENT_BALANCE(HttpStatus.UNPROCESSABLE_ENTITY, 14013, "Insufficient balance"),
    WRONG_PASSWORD(HttpStatus.UNAUTHORIZED, 14014, "Wrong password"),
    IDEMPOTENCY_KEY_REQUIRED(HttpStatus.BAD_REQUEST, 14015, "Idempotency-Key header is required (at most 64 characters)"),
    CONCURRENT_CHANGE(HttpStatus.CONFLICT, 14016, "The account changed at the same time, try again"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 14099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
