package com.huntercodexs.cinegate.partnersimulator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.CheckoutChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.checkout.PixSettlementRequestDto;
import com.huntercodexs.cinegate.partnersimulator.event.WebhookSigner;
import com.huntercodexs.cinegate.partnersimulator.service.CheckoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.ConstraintViolation;
import javax.validation.Validation;
import javax.validation.Validator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * PIX settlement notices of the bank of the payer (BANK-SIMULATOR, spec 042): in the real chain, the bank of the
 * customer settles the transfer and tells the receiver (the cinema), which then tells the platform (CHARGE_PAID).
 * Outside the API prefix (no X-Api-Key, no injected faults); signed by the bank with HMAC-SHA256 over the raw body
 * (X-Timestamp + X-Signature, same scheme as the partner events of spec 003).
 */
@Slf4j
@RestController
@RequestMapping(path = "${pix.prefix}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "PIX settlement", description = "Notice of the bank of the payer: the PIX of a charge was paid (spec 042)")
public class PixSettlementController {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Autowired
    CheckoutService service;

    @Autowired
    Clock clock;

    @Value("${partner.pix.bank-secret:bank-demo-pix-secret-0001}")
    String bankSecret = "bank-demo-pix-secret-0001";

    @Value("${partner.pix.signature-tolerance-seconds:300}")
    long toleranceSeconds = 300;

    @Operation(summary = "The bank of the payer settled the PIX of a charge (pays it and announces CHARGE_PAID)")
    @ApiResponse(responseCode = "401", description = "Invalid or expired signature (9025)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Expired (9016), not pending (9017) or another method (9020)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Not the PIX of a charge (9021) or another amount (9024)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/settlements", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CheckoutChargeDto settle(@RequestHeader(value = WebhookSigner.TIMESTAMP_HEADER, required = false) String timestamp,
                                    @RequestHeader(value = WebhookSigner.SIGNATURE_HEADER, required = false) String signature,
                                    @RequestBody byte[] body) {
        if (!WebhookSigner.isWithinWindow(timestamp, clock.instant().getEpochSecond(), toleranceSeconds)
                || !WebhookSigner.isValid(bankSecret, timestamp, body, signature)) {
            log.warn("PIX settlement refused: invalid or expired signature");
            throw new ApiException(ApiError.INVALID_BANK_SIGNATURE);
        }
        return service.settlePix(parse(body));
    }

    private static PixSettlementRequestDto parse(byte[] body) {
        PixSettlementRequestDto request;
        try {
            request = JSON.readValue(new String(body, StandardCharsets.UTF_8), PixSettlementRequestDto.class);
        } catch (IOException e) {
            throw new ApiException(ApiError.INVALID_DATA);
        }
        Set<ConstraintViolation<PixSettlementRequestDto>> violations = VALIDATOR.validate(request);
        if (!violations.isEmpty()) {
            String fields = violations.stream().map(v -> v.getPropertyPath().toString()).distinct().sorted()
                    .collect(Collectors.joining(", "));
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [" + fields + "]");
        }
        return request;
    }
}
