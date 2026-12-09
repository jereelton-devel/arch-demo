package com.huntercodexs.cinegate.users.config.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * CINEGATE-USERS error codes (2000-2099).
 */
@Getter
@AllArgsConstructor
public enum ApiError {

    INVALID_DATA(HttpStatus.BAD_REQUEST, 2000, "Invalid data, please check the request"),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, 2001, "User not found"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, 2002, "Email already registered"),
    TERMS_NOT_ACCEPTED(HttpStatus.UNPROCESSABLE_ENTITY, 2003, "Terms of use not accepted or outdated version"),
    DOCUMENT_ALREADY_EXISTS(HttpStatus.CONFLICT, 2004, "Document (CPF) already registered"),
    INVALID_VERIFICATION_TOKEN(HttpStatus.BAD_REQUEST, 2005, "Invalid, expired or used verification token"),
    ACCOUNT_ALREADY_VERIFIED(HttpStatus.CONFLICT, 2006, "Account already verified"),
    ADDRESS_REJECTED(HttpStatus.UNPROCESSABLE_ENTITY, 2007, "Address rejected (check the postal code)"),
    SIGN_UP_SERVICE_FAILURE(HttpStatus.BAD_GATEWAY, 2008, "A service needed by the account failed, try again later"),
    CUSTOMER_REQUIRED(HttpStatus.UNAUTHORIZED, 2009, "Customer login required"),
    CUSTOMER_EMAIL_LOCKED(HttpStatus.UNPROCESSABLE_ENTITY, 2010,
            "The email of a customer account is its login and cannot be changed here"),
    CUSTOMER_DOCUMENT_MISSING(HttpStatus.UNPROCESSABLE_ENTITY, 2011, "The account has no CPF"),
    INVALID_ACCOUNT_TOKEN(HttpStatus.BAD_REQUEST, 2012, "Invalid, expired or used link of the account"),
    CURRENT_PASSWORD_MISMATCH(HttpStatus.UNPROCESSABLE_ENTITY, 2013, "The current password does not match"),
    SAME_EMAIL(HttpStatus.UNPROCESSABLE_ENTITY, 2014, "The new email is the email of the account"),
    ACCOUNT_LOCKED(HttpStatus.LOCKED, 2015, "Account locked after failed attempts, try again later"),
    SAME_PASSWORD(HttpStatus.UNPROCESSABLE_ENTITY, 2016, "The new password is the current password"),
    UNKNOWN(HttpStatus.INTERNAL_SERVER_ERROR, 2099, "Unknown error");

    private final HttpStatus httpStatus;
    private final int errorCode;
    private final String message;
}
