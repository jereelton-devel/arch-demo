package com.huntercodexs.banksimulator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.banksimulator.card.Merchant;
import com.huntercodexs.banksimulator.card.MerchantDirectory;
import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiErrorDto;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.dto.AuthorizationDto;
import com.huntercodexs.banksimulator.dto.AuthorizationRequestDto;
import com.huntercodexs.banksimulator.service.CardAuthorizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import javax.validation.ConstraintViolation;
import javax.validation.Validator;
import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Debit card authorizations asked by the accredited merchants (spec 043), machine to machine: signed over the raw body
 * (X-Merchant-Id, X-Timestamp, X-Signature), outside the prefix of the bank app.
 */
@RestController
@RequestMapping(path = "${bank.card.prefix:/bank-simulator/card}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Card Authorizations", description = "The bank as the issuer of the debit card, for the merchants (spec 043)")
@ApiResponse(responseCode = "401", description = "Unknown merchant or invalid signature (14027)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class MerchantCardController {

    static final String MERCHANT_HEADER = "X-Merchant-Id";
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    MerchantDirectory merchants;

    @Autowired
    CardAuthorizationService service;

    @Autowired
    Validator validator;

    @Operation(summary = "Authorize a purchase: checks the card and the balance and debits at once")
    @ApiResponse(responseCode = "422", description = "Declined: 14021 card, 14022 blocked, 14023 expired, 14024 CVV, "
            + "14013 balance, 14002 account locked", content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/authorizations", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AuthorizationDto authorize(@RequestHeader(value = MERCHANT_HEADER, required = false) String merchantId,
                                      @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
                                      @RequestHeader(value = "X-Signature", required = false) String signature,
                                      @RequestBody(required = false) byte[] body) {
        Merchant merchant = merchants.verify(merchantId, timestamp, signature, body == null ? new byte[0] : body);
        return service.authorize(merchant, parse(body));
    }

    @Operation(summary = "Refund an authorization of the merchant (the money goes back to the account)")
    @ApiResponse(responseCode = "404", description = "Authorization not found (14025)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/authorizations/{authorizationCode:[A-Z0-9]{10}}/refunds")
    public AuthorizationDto refund(@PathVariable String authorizationCode,
                                   @RequestHeader(value = MERCHANT_HEADER, required = false) String merchantId,
                                   @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
                                   @RequestHeader(value = "X-Signature", required = false) String signature,
                                   @RequestBody(required = false) byte[] body) {
        Merchant merchant = merchants.verify(merchantId, timestamp, signature, body == null ? new byte[0] : body);
        return service.refund(merchant, authorizationCode);
    }

    private AuthorizationRequestDto parse(byte[] body) {
        AuthorizationRequestDto request;
        try {
            request = JSON.readValue(body, AuthorizationRequestDto.class);
        } catch (IOException | RuntimeException e) {
            throw new ApiException(ApiError.INVALID_DATA);
        }
        Set<ConstraintViolation<AuthorizationRequestDto>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " ["
                    + violations.stream().map(v -> v.getPropertyPath().toString()).sorted().distinct()
                    .collect(Collectors.joining(", ")) + "]");
        }
        return request;
    }
}
