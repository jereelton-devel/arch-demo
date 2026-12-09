package com.huntercodexs.cinegate.users.account.controller;

import com.huntercodexs.cinegate.users.account.dto.*;
import com.huntercodexs.cinegate.users.account.service.AccountSecurityService;
import com.huntercodexs.cinegate.users.config.error.ApiErrorDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * Self-service of the account (spec 017): password reset (anonymous), password change and e-mail change (logged
 * customer, X-Customer-Id set by the router) and the confirmation of the new e-mail (anonymous: the link may be
 * opened on another device).
 */
@RestController
@RequestMapping(path = "${api.prefix}/accounts", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Account self-service", description = "Password reset, password change and e-mail change")
@ApiResponse(responseCode = "400", description = "Invalid data (2000) or invalid, expired or used link (2012)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class AccountSecurityController {

    private final AccountSecurityService service;

    public AccountSecurityController(AccountSecurityService service) {
        this.service = service;
    }

    @Operation(summary = "Forgot the password (anonymous); always 202",
            description = "An active account gets the link by e-mail, once per interval; the answer is the same for "
                    + "any e-mail, so it does not tell who has an account")
    @ApiResponse(responseCode = "202", description = "Accepted")
    @PostMapping(path = "/password/forgot", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> forgot(@Valid @RequestBody ForgotPasswordRequestDto request) {
        service.forgotPassword(request.getEmail());
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "New password with the link received by e-mail (anonymous); every session ends")
    @ApiResponse(responseCode = "204", description = "Password changed")
    @ApiResponse(responseCode = "502", description = "A service needed by the account failed (2008)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/password/reset", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> reset(@Valid @RequestBody PasswordResetRequestDto request) {
        service.resetPassword(request.getToken(), request.getNewPassword());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Change the password of the logged customer; every session ends (the app logs in again)")
    @ApiResponse(responseCode = "204", description = "Password changed")
    @ApiResponse(responseCode = "401", description = "No logged customer (2009)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Wrong current password (2013) or new = current (2016)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "423", description = "Locked after failed attempts (2015)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PutMapping(path = "/me/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> changePassword(
            @Parameter(hidden = true) @RequestHeader(value = AccountController.CUSTOMER_HEADER, required = false) String customer,
            @Valid @RequestBody PasswordChangeRequestDto request) {
        service.changePassword(customer, request.getCurrentPassword(), request.getNewPassword());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Ask for a new e-mail (logged customer): the link goes to the new address",
            description = "The current e-mail stays the login until the confirmation; the owner of the account "
                    + "(userId) never changes")
    @ApiResponse(responseCode = "202", description = "Waiting for the confirmation (pendingEmail)")
    @ApiResponse(responseCode = "409", description = "E-mail of another account (2002)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Wrong current password (2013) or same e-mail (2014)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "423", description = "Locked after failed attempts (2015)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/me/email", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AccountDto> requestEmailChange(
            @Parameter(hidden = true) @RequestHeader(value = AccountController.CUSTOMER_HEADER, required = false) String customer,
            @Valid @RequestBody EmailChangeRequestDto request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(service.requestEmailChange(customer, request.getNewEmail(), request.getCurrentPassword()));
    }

    @Operation(summary = "Cancel the new e-mail waiting for the confirmation (logged customer)")
    @DeleteMapping("/me/email")
    public AccountDto cancelEmailChange(
            @Parameter(hidden = true) @RequestHeader(value = AccountController.CUSTOMER_HEADER, required = false) String customer) {
        return service.cancelEmailChange(customer);
    }

    @Operation(summary = "Confirm the new e-mail with the link received in it (anonymous)")
    @ApiResponse(responseCode = "409", description = "The e-mail was taken by another account meanwhile (2002)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/email/confirmation", consumes = MediaType.APPLICATION_JSON_VALUE)
    public EmailDto confirmEmailChange(@Valid @RequestBody EmailConfirmationRequestDto request) {
        return service.confirmEmailChange(request.getToken());
    }
}
