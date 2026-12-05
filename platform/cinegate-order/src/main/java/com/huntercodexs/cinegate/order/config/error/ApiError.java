package com.huntercodexs.cinegate.order.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-ORDER error codes (5000-5099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 5000, "Invalid data, please check the request"),
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, 5001, "Order not found"),
    USER_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 5002, "User not found"),
    PARTNER_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 5003, "Partner not found"),
    SHOWTIME_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 5004, "Showtime not found"),
    SEAT_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, 5005, "Seat not found in the showtime room"),
    SEAT_UNAVAILABLE(HttpStatus.CONFLICT, 5006, "Seat unavailable"),
    ORDER_NOT_CANCELABLE(HttpStatus.CONFLICT, 5007, "The order cannot be canceled"),
    USERS_SERVICE_FAIL(HttpStatus.BAD_GATEWAY, 5008, "CINEGATE-USERS request failed"),
    PARTNER_INTEGRATION_FAIL(HttpStatus.BAD_GATEWAY, 5009, "CINEGATE-PARTNER-INTEGRATION request failed"),
    ORDER_NOT_PAYABLE(HttpStatus.CONFLICT, 5010, "The order cannot be paid"),
    PAYMENT_SERVICE_FAIL(HttpStatus.BAD_GATEWAY, 5011, "CINEGATE-PAYMENT request failed"),
    INVOICE_SERVICE_FAIL(HttpStatus.BAD_GATEWAY, 5012, "CINEGATE-INVOICE request failed"),
    RESERVATION_EXPIRED(HttpStatus.CONFLICT, 5013, "The seat reservation expired; the order was canceled"),
    TICKET_TYPES_INCOMPLETE(HttpStatus.UNPROCESSABLE_ENTITY, 5014, "Choose a ticket type for every seat before confirming"),
    INVALID_TICKET_TYPE(HttpStatus.UNPROCESSABLE_ENTITY, 5015, "Every seat of the order needs exactly one ticket type offered in the showtime"),
    QUANTITY_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY, 5016, "quantity must be the number of seats of the order"),
    INVALID_CALLBACK(HttpStatus.BAD_REQUEST, 5017, "Invalid internal callback"),
    RESERVATION_LOST(HttpStatus.CONFLICT, 5018, "The seats were lost after the payment; the payment was refunded"),
    ORDER_NOT_EDITABLE(HttpStatus.CONFLICT, 5019, "Ticket types can only be chosen and confirmed while the order is RESERVED"),
    CONCURRENT_UPDATE(HttpStatus.CONFLICT, 5020, "The order was changed at the same time; try again"),
    CUSTOMER_MISMATCH(HttpStatus.FORBIDDEN, 5021, "The order must be created for the logged customer"),
    CUSTOMER_DOCUMENT_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, 5022, "The account has no CPF to put on the invoice"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 5099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
