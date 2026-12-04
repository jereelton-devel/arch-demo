package com.huntercodexs.archdemo.partnerintegration.config.error;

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
        super(message);
        this.httpStatus = error.getHttpStatus();
        this.errorCode = error.getErrorCode();
    }
}
