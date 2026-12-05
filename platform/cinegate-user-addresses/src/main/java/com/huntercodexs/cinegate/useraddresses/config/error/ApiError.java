package com.huntercodexs.cinegate.useraddresses.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-USER-ADDRESSES error codes (3000-3099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 3000, "Invalid data, please check the request"),
    ADDRESS_NOT_FOUND(HttpStatus.NOT_FOUND, 3001, "Address not found"),
    USER_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 3002, "User not found"),
    POSTAL_CODE_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 3003, "Postal code not found"),
    USERS_SERVICE_FAIL(HttpStatus.BAD_GATEWAY, 3004, "CINEGATE-USERS request failed"),
    CEP_SERVICE_FAIL(HttpStatus.BAD_GATEWAY, 3005, "Postal code service (CINEGATE-POSTAL-CODE) request failed"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 3099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
