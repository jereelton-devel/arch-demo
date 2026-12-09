package com.huntercodexs.cinegate.router.config.setup;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public enum RouterMessagesSetup {

    SERVICE_TOKEN_OK(
            HttpStatus.OK,
            20000,
            "service token ok"),

    SERVICE_TOKEN_ACCESS_CODE_ERROR(
            HttpStatus.UNAUTHORIZED,
            50001,
            "invalid access code"),

    SERVICE_TOKEN_ACCESS_TOKEN_ERROR(
            HttpStatus.UNAUTHORIZED,
            50002,
            "invalid access token"),

    SERVICE_TOKEN_BAD_REQUEST_ERROR(
            HttpStatus.BAD_REQUEST,
            50003,
            "service token (bad request)"),

    SERVICE_TOKEN_NOT_FOUND_ERROR(
            HttpStatus.NOT_FOUND,
            50004,
            "service token (not found)"),

    SERVICE_TOKEN_INTERNAL_ERROR(
            HttpStatus.INTERNAL_SERVER_ERROR,
            50005,
            "service token (internal error)"),

    SERVICE_TOKEN_BAD_GATEWAY_ERROR(
            HttpStatus.BAD_GATEWAY,
            50006,
            "service token (bad gateway)"),

    SERVICE_TOKEN_UNKNOWN_ERROR(
            HttpStatus.NOT_IMPLEMENTED,
            50007,
            "service token (unknown error)"),

    SERVICE_INVALID_PATH_ERROR(
            HttpStatus.BAD_REQUEST,
            50008,
            "invalid request path"),

    SERVICE_ROUTE_FORBIDDEN_ERROR(
            HttpStatus.FORBIDDEN,
            50009,
            "route not allowed for this access code"),

    SERVICE_PARTNER_HEADER_ERROR(
            HttpStatus.BAD_REQUEST,
            50010,
            "X-Partner-Code is set by the router and cannot be sent by the client"),

    SERVICE_INTERNAL_ROUTE_ERROR(
            HttpStatus.FORBIDDEN,
            50011,
            "internal route reserved to internal access codes"),

    SERVICE_CUSTOMER_HEADER_ERROR(
            HttpStatus.BAD_REQUEST,
            50012,
            "X-Customer-Id is set by the router and cannot be sent by the client"),

    SERVICE_CUSTOMER_LOGIN_REQUIRED_ERROR(
            HttpStatus.UNAUTHORIZED,
            50013,
            "customer login required"),

    SERVICE_TOKEN_CLIENT_MISMATCH_ERROR(
            HttpStatus.UNAUTHORIZED,
            50014,
            "access token does not belong to the client of this access code"),

    SERVICE_ADMIN_NETWORK_ERROR(
            HttpStatus.FORBIDDEN,
            50015,
            "admin not allowed from this network");

    public HttpStatus httpStatus;
    public int code;
    public String message;
}
