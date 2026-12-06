package com.huntercodexs.cinegate.payment.controller;

import com.huntercodexs.cinegate.payment.domain.PublicId;
import com.huntercodexs.cinegate.payment.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.payment.dto.PaymentResponseDto;
import com.huntercodexs.cinegate.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

/**
 * Routes for other services only: the ROUTER accepts /internal/ just with the internal Access-Code (SYS-INTERNAL).
 */
@RestController
@RequestMapping(path = "${api.prefix}/internal/payments", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Payments (internal)", description = "Called by CINEGATE-ORDER through the ROUTER (Access-Code SYS-INTERNAL)")
public class InternalPaymentController {

    @Autowired
    PaymentService service;

    @Operation(summary = "Refund an approved payment (idempotent)")
    @ApiResponse(responseCode = "404", description = "Payment not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Payment not approved (6004)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping("/{id:" + PublicId.PATTERN + "}/refund")
    public PaymentResponseDto refund(@PathVariable String id) {
        return service.refund(id);
    }
}
