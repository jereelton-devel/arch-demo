package com.huntercodexs.cinegate.partnersimulator.config.error;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus httpStatus;
    private final int errorCode;
    /*debit card declined (9027, spec 043): the reason answered by the bank*/
    private final String reason;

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
        this.reason = null;
    }

    /** Debit card declined (9027) with the reason. */
    public ApiException(ApiError error, String message, String reason) {
        super(message);
        this.httpStatus = error.getHttpStatus();
        this.errorCode = error.getErrorCode();
        this.reason = reason;
    }
}
