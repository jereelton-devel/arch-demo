package com.huntercodexs.cinegate.mailer.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-MAILER error codes (4000-4099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 4000, "Invalid data, please check the request"),
    MESSAGE_NOT_FOUND(HttpStatus.NOT_FOUND, 4001, "Message not found"),
    USER_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 4002, "User not found"),
    USERS_SERVICE_FAIL(HttpStatus.BAD_GATEWAY, 4003, "CINEGATE-USERS request failed"),
    MAIL_SEND_FAIL(HttpStatus.BAD_GATEWAY, 4004, "Email could not be sent (SMTP failure)"),
    NO_PENDING_EMAIL(HttpStatus.UNPROCESSABLE_ENTITY, 4005, "The user has no e-mail waiting for confirmation"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 4099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
