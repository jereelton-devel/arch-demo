package com.huntercodexs.banksimulator.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * BANK-SIMULATOR error codes (14000-14099, specs 042 and 043).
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
    /*debit card (spec 043): declines answered to the merchant, and the card of the customer*/
    INVALID_CARD(HttpStatus.UNPROCESSABLE_ENTITY, 14021, "Card declined: unknown card or wrong data"),
    CARD_BLOCKED(HttpStatus.UNPROCESSABLE_ENTITY, 14022, "Card declined: the card is blocked"),
    CARD_EXPIRED(HttpStatus.UNPROCESSABLE_ENTITY, 14023, "Card declined: the card expired"),
    WRONG_CVV(HttpStatus.UNPROCESSABLE_ENTITY, 14024, "Card declined: wrong security code"),
    AUTHORIZATION_NOT_FOUND(HttpStatus.NOT_FOUND, 14025, "Card authorization not found"),
    NO_CARD(HttpStatus.NOT_FOUND, 14026, "The account has no debit card"),
    INVALID_MERCHANT(HttpStatus.UNAUTHORIZED, 14027, "Unknown merchant or invalid signature"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 14099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
