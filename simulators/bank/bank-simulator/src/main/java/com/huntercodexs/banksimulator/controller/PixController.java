package com.huntercodexs.banksimulator.controller;

import com.huntercodexs.banksimulator.config.error.ApiErrorDto;
import com.huntercodexs.banksimulator.dto.PixPaymentDto;
import com.huntercodexs.banksimulator.dto.PixPaymentRequestDto;
import com.huntercodexs.banksimulator.dto.PixPreviewDto;
import com.huntercodexs.banksimulator.dto.PixPreviewRequestDto;
import com.huntercodexs.banksimulator.service.PixService;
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
@RequestMapping(path = "${api.prefix}/pix", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "PIX", description = "Pay the PIX \"copia e cola\" of a receiver (spec 042)")
@ApiResponse(responseCode = "401", description = "Session missing, invalid or expired (14003)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "422", description = "Unknown PIX code (14010)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "409", description = "Charge expired or already paid (14011)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "502", description = "The receiver did not answer (14012)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class PixController {

    @Autowired
    SessionService sessions;

    @Autowired
    PixService service;

    @Operation(summary = "Who receives and how much (looked up at the receiver), before confirming")
    @PostMapping(path = "/preview", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PixPreviewDto preview(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                 @Valid @RequestBody PixPreviewRequestDto request) {
        sessions.account(authorization);
        return service.preview(request.getPixCode().trim());
    }

    @Operation(summary = "Pay: password, debit, signed notice to the receiver (the same Idempotency-Key pays once)")
    @ApiResponse(responseCode = "400", description = "Idempotency-Key missing (14015)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "401", description = "Wrong password (14014)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "423", description = "Locked by wrong passwords (14002)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/payments", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PixPaymentDto pay(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                             @Valid @RequestBody PixPaymentRequestDto request) {
        return service.pay(sessions.account(authorization), idempotencyKey, request);
    }
}
