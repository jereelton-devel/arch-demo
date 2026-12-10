package com.huntercodexs.banksimulator.controller;

import com.huntercodexs.banksimulator.config.error.ApiErrorDto;
import com.huntercodexs.banksimulator.dto.CardDto;
import com.huntercodexs.banksimulator.dto.IssuedCardDto;
import com.huntercodexs.banksimulator.dto.PasswordRequestDto;
import com.huntercodexs.banksimulator.service.CardService;
import com.huntercodexs.banksimulator.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@RestController
@RequestMapping(path = "${api.prefix}/cards/me", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Debit Card", description = "Virtual debit card of the account of the session (spec 043)")
@ApiResponse(responseCode = "401", description = "Session missing, invalid or expired (14003) or wrong password (14014)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class CardController {

    @Autowired
    SessionService sessions;

    @Autowired
    CardService service;

    @Operation(summary = "The card of the account, masked")
    @ApiResponse(responseCode = "404", description = "No card (14026)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping
    public CardDto mine(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return service.mine(sessions.account(authorization));
    }

    @Operation(summary = "Issue a new virtual card (number and CVV answered only now; the old card is canceled)")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public IssuedCardDto issue(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                               @Valid @RequestBody PasswordRequestDto request) {
        return service.issue(sessions.account(authorization), request.getPassword());
    }

    @Operation(summary = "Block the card (purchases declined with 14022)")
    @PostMapping(path = "/block", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CardDto block(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                         @Valid @RequestBody PasswordRequestDto request) {
        return service.block(sessions.account(authorization), request.getPassword(), true);
    }

    @Operation(summary = "Unblock the card")
    @PostMapping(path = "/unblock", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CardDto unblock(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                           @Valid @RequestBody PasswordRequestDto request) {
        return service.block(sessions.account(authorization), request.getPassword(), false);
    }
}
