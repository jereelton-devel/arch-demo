package com.huntercodexs.cinegate.shortener.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-SHORTENER error codes (13000-13099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 13000, "Invalid data, please check the request"),
    TARGET_NOT_ALLOWED(HttpStatus.BAD_REQUEST, 13001,
            "Invalid target URL or origin not allowed (http/https, no credentials, allowed origins only)"),
    INVALID_VALIDITY(HttpStatus.BAD_REQUEST, 13002, "Invalid validity of the link (ttlSeconds out of the range)"),
    CODE_NOT_GENERATED(HttpStatus.INTERNAL_SERVER_ERROR, 13003, "A unique code could not be generated, try again"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 13099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
