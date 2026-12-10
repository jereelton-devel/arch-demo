package com.huntercodexs.cinegate.partnersimulator.config.error;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiErrorDto> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.getHttpStatus()).body(new ApiErrorDto(ex.getErrorCode(), ex.getMessage(), ex.getReason()));
    }

    /*two concurrent changes of the same seat: the loser gets "seat unavailable", never a double sale*/
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiErrorDto> handleConcurrentChange(ObjectOptimisticLockingFailureException ex) {
        log.warn("Concurrent seat change: " + ex.getMessage());
        return error(ApiError.SEAT_UNAVAILABLE, ApiError.SEAT_UNAVAILABLE.getMessage() + " [concurrent change]");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorDto> handleValidation(MethodArgumentNotValidException ex) {
        String fields = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getField)
                .distinct()
                .sorted()
                .collect(Collectors.joining(", "));
        return error(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [" + fields + "]");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiErrorDto> handleUnreadable(Exception ex) {
        return error(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage());
    }

    /*value objects (domain package) reject invalid values with IllegalArgumentException*/
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorDto> handleInvalidValue(IllegalArgumentException ex) {
        return error(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [" + ex.getMessage() + "]");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorDto> handleMethod(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(new ApiErrorDto(HttpStatus.METHOD_NOT_ALLOWED.value(), ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorDto> handleUnknown(Exception ex) {
        log.error("Unexpected error", ex);
        return error(ApiError.UNKNOWN, ApiError.UNKNOWN.getMessage());
    }

    private static ResponseEntity<ApiErrorDto> error(ApiError error, String message) {
        return ResponseEntity.status(error.getHttpStatus()).body(new ApiErrorDto(error.getErrorCode(), message));
    }
}
