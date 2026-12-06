package com.huntercodexs.cinegate.payment.controller;

import com.huntercodexs.cinegate.payment.domain.PublicId;
import com.huntercodexs.cinegate.payment.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.payment.dto.PaymentRequestDto;
import com.huntercodexs.cinegate.payment.dto.PaymentResponseDto;
import com.huntercodexs.cinegate.payment.dto.SimulatePixRequestDto;
import com.huntercodexs.cinegate.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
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
import java.util.List;

@RestController
@RequestMapping(path = "${api.prefix}/payments", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Payments", description = "Payments of the orders (simulated acquirer)")
@ApiResponse(responseCode = "400", description = "Invalid data",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class PaymentController {

    @Autowired
    PaymentService service;

    @Operation(summary = "Charge an order", description = "Always 201: the body tells whether the acquirer "
            + "APPROVED or REFUSED the card payment; a PIX is PENDING (pixQrCode, expiresAt) until settled or expired")
    @ApiResponse(responseCode = "201", description = "Payment recorded (APPROVED, REFUSED or PENDING)")
    @ApiResponse(responseCode = "409", description = "The order already has an approved or pending payment",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PaymentResponseDto> pay(@Valid @RequestBody PaymentRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.pay(request));
    }

    @Operation(summary = "Demo: the simulated acquirer settles a pending PIX now (paid or not); CINEGATE-ORDER is notified")
    @ApiResponse(responseCode = "404", description = "Payment not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Not a pending PIX (6005)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/{id:" + PublicId.PATTERN + "}/simulate-pix", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PaymentResponseDto simulatePix(@PathVariable String id, @Valid @RequestBody SimulatePixRequestDto request) {
        return service.simulatePix(id, request.getApprove());
    }

    @Operation(summary = "List payments (optionally of one order)")
    @GetMapping
    public List<PaymentResponseDto> list(@RequestParam(required = false) String orderId) {
        return service.list(orderId);
    }

    @Operation(summary = "Get a payment")
    @ApiResponse(responseCode = "404", description = "Payment not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}")
    public PaymentResponseDto get(@PathVariable String id) {
        return service.get(id);
    }
}
