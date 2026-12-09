package com.huntercodexs.cinegate.authorizator.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-AUTHORIZATOR error codes (10000-10099), used by the internal customer credential routes (spec 015).
 * The OAuth2 endpoints keep the standard OAuth2 error format.
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 10000, "Invalid data, please check the request"),
    CREDENTIAL_ALREADY_EXISTS(HttpStatus.CONFLICT, 10001, "Customer credential already exists for this user or email"),
    CREDENTIAL_NOT_FOUND(HttpStatus.NOT_FOUND, 10002, "Customer credential not found"),
    PASSWORD_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY, 10003, "The password does not match"),
    CREDENTIAL_LOCKED(HttpStatus.LOCKED, 10004, "Customer credential locked after failed attempts, try again later"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 10099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
