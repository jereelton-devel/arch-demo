package com.huntercodexs.cinegate.order.controller;

import com.huntercodexs.cinegate.order.domain.PublicId;
import com.huntercodexs.cinegate.order.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.order.dto.OrderResponseDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventAckDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventDto;
import com.huntercodexs.cinegate.order.dto.internal.PaymentEventDto;
import com.huntercodexs.cinegate.order.service.OrderEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

/**
 * Callbacks of other services (spec 003). The ROUTER only lets /internal/ paths through with the internal Access-Code
 * (SYS-INTERNAL). Both are idempotent: the callers deliver again on any error.
 */
@RestController
@Tag(name = "Internal", description = "Callbacks of CINEGATE-PAYMENT and CINEGATE-PARTNER-INTEGRATION (internal Access-Code only)")
@RequestMapping(path = "${api.prefix}/internal", produces = MediaType.APPLICATION_JSON_VALUE)
@ApiResponse(responseCode = "400", description = "Invalid data (5000) or invalid callback (5017)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class InternalOrderController {

    @Autowired
    OrderEventService service;

    @Operation(summary = "Payment settled (PIX approved, refused or expired)",
            description = "PAYMENT_PENDING: approved -> seats confirmed, PAID, invoice, e-mail (seats lost: refund, "
                    + "CANCELED RESERVATION_LOST); refused/expired -> seats released, CANCELED. Approved on a "
                    + "CANCELED/REFUNDED order -> refund. Repeated events change nothing")
    @ApiResponse(responseCode = "404", description = "Order not found (5001)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Concurrent change (5020); deliver again",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "502", description = "Partner, invoice or payment unreachable; deliver again",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/orders/{id:" + PublicId.PATTERN + "}/payment-events", consumes = MediaType.APPLICATION_JSON_VALUE)
    public OrderResponseDto paymentEvent(@PathVariable String id, @Valid @RequestBody PaymentEventDto event) {
        return service.onPaymentEvent(id, event);
    }

    @Operation(summary = "Partner event (reservation expired/released, showtime canceled, seats changed)",
            description = "Reservation events cancel the open orders of the reservation; SHOWTIME_CANCELED cancels the "
                    + "open orders and refunds the paid ones (REFUNDED). Repeated eventId -> DUPLICATE")
    @ApiResponse(responseCode = "409", description = "Concurrent change (5020); deliver again",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/partner-events", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PartnerEventAckDto partnerEvent(@Valid @RequestBody PartnerEventDto event) {
        return service.onPartnerEvent(event);
    }
}
