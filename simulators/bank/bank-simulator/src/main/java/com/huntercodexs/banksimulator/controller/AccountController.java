package com.huntercodexs.banksimulator.controller;

import com.huntercodexs.banksimulator.config.error.ApiErrorDto;
import com.huntercodexs.banksimulator.dto.AccountDto;
import com.huntercodexs.banksimulator.dto.DepositRequestDto;
import com.huntercodexs.banksimulator.dto.EntryDto;
import com.huntercodexs.banksimulator.service.AccountService;
import com.huntercodexs.banksimulator.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping(path = "${api.prefix}/accounts/me", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Account", description = "Balance, statement and demo deposit of the account of the session (spec 042)")
@ApiResponse(responseCode = "401", description = "Session missing, invalid or expired (14003)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class AccountController {

    @Autowired
    SessionService sessions;

    @Autowired
    AccountService service;

    @Operation(summary = "Holder, branch, account and balance")
    @GetMapping
    public AccountDto me(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return service.me(sessions.account(authorization));
    }

    @Operation(summary = "Statement, most recent first (total in X-Total-Count)")
    @GetMapping("/statement")
    public ResponseEntity<List<EntryDto>> statement(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        Page<EntryDto> result = service.statement(sessions.account(authorization), page, size);
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(result.getTotalElements()))
                .body(result.getContent());
    }

    @Operation(summary = "Demo money for the account (no real money; at most bank.demo.max-deposit at a time)")
    @ApiResponse(responseCode = "400", description = "Invalid amount (14004)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/deposits", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public EntryDto deposit(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                            @Valid @RequestBody DepositRequestDto request) {
        return service.deposit(sessions.account(authorization), request.getAmount());
    }
}
