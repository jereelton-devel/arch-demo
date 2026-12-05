package com.huntercodexs.cinegate.users.account.controller;

import com.huntercodexs.cinegate.users.account.dto.*;
import com.huntercodexs.cinegate.users.account.service.AccountService;
import com.huntercodexs.cinegate.users.account.service.TermsService;
import com.huntercodexs.cinegate.users.config.error.ApiErrorDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * Customer account (spec 015), reached by the customer app (Access-Code APP-WEB). The router forwards the logged
 * customer as X-Customer-Id; terms, sign-up and verification are anonymous routes.
 */
@RestController
@RequestMapping(path = "${api.prefix}/accounts", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Accounts", description = "Customer self sign-up, email verification and profile")
@ApiResponse(responseCode = "400", description = "Invalid data",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class AccountController {

    static final String CUSTOMER_HEADER = "X-Customer-Id";

    private final TermsService termsService;
    private final AccountService accountService;

    @Autowired
    public AccountController(TermsService termsService, AccountService accountService) {
        this.termsService = termsService;
        this.accountService = accountService;
    }

    @Operation(summary = "Terms of use in force (anonymous)")
    @GetMapping("/terms")
    public TermsDto terms() {
        return termsService.current();
    }

    @Operation(summary = "Customer sign-up (anonymous): account pending until the email is verified")
    @ApiResponse(responseCode = "201", description = "Account created, verification email sent")
    @ApiResponse(responseCode = "409", description = "Email (2002) or CPF (2004) already registered",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Terms not accepted (2003) or address refused (2007)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "502", description = "A service of the sign-up failed (2008); nothing was kept",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/sign-up", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AccountStatusDto> signUp(@Valid @RequestBody SignUpRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.signUp(request));
    }

    @Operation(summary = "Verify the email with the token received (anonymous): the account becomes ACTIVE")
    @ApiResponse(responseCode = "409", description = "Account already verified (2006)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/verification", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AccountStatusDto verify(@Valid @RequestBody VerificationRequestDto request) {
        return accountService.verify(request.getToken());
    }

    @Operation(summary = "Resend the verification email (anonymous); always 202")
    @ApiResponse(responseCode = "202", description = "Accepted (sent only to a pending account, once per interval)")
    @PostMapping(path = "/verification/resend", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> resend(@Valid @RequestBody ResendRequestDto request) {
        accountService.resend(request.getEmail());
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Data of the logged customer")
    @ApiResponse(responseCode = "401", description = "No logged customer (2009)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/me")
    public AccountDto me(@Parameter(hidden = true) @RequestHeader(value = CUSTOMER_HEADER, required = false) String customer) {
        return accountService.me(customer);
    }

    @Operation(summary = "Update the profile of the logged customer (name, phone, birth date)")
    @ApiResponse(responseCode = "401", description = "No logged customer (2009)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PutMapping(path = "/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AccountDto updateMe(
            @Parameter(hidden = true) @RequestHeader(value = CUSTOMER_HEADER, required = false) String customer,
            @Valid @RequestBody ProfileRequestDto request) {
        return accountService.updateMe(customer, request);
    }

    @Operation(summary = "Accept the terms of use in force (logged customer)",
            description = "Spec 016: accounts of an older version keep buying (termsUpdateAvailable in GET /me); "
                    + "accepting the version already accepted changes nothing")
    @ApiResponse(responseCode = "401", description = "No logged customer (2009)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Not the version in force (2003)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/me/terms", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AccountDto acceptTerms(
            @Parameter(hidden = true) @RequestHeader(value = CUSTOMER_HEADER, required = false) String customer,
            @Valid @RequestBody TermsAcceptanceRequestDto request) {
        return accountService.acceptTerms(customer, request);
    }
}
