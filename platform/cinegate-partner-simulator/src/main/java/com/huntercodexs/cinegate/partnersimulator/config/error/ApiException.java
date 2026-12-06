package com.huntercodexs.cinegate.partnersimulator.config.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final int errorCode;

    public ApiException(ApiError error) {
        this(error, error.getMessage());
    }

    public ApiException(ApiError error, String message) {
        this(error, error.getHttpStatus(), message);
    }

    /** Same error code with another HTTP status (demo controls: injected faults). */
    public ApiException(ApiError error, HttpStatus httpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = error.getErrorCode();
    }
}
