package com.huntercodexs.cinegate.order.controller;

import com.huntercodexs.cinegate.order.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventAckDto;
import com.huntercodexs.cinegate.order.dto.internal.PartnerEventDto;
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
 * Callbacks of other services (specs 003 and 026). The ROUTER only lets /internal/ paths through with the internal
 * Access-Code (SYS-INTERNAL). Idempotent: the caller delivers again on any error.
 */
@RestController
@Tag(name = "Internal", description = "Callbacks of CINEGATE-PARTNER-INTEGRATION (internal Access-Code only)")
@RequestMapping(path = "${api.prefix}/internal", produces = MediaType.APPLICATION_JSON_VALUE)
@ApiResponse(responseCode = "400", description = "Invalid data (5000) or invalid callback (5017)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class InternalOrderController {

    @Autowired
    OrderEventService service;

    @Operation(summary = "Partner event (reservation, showtime, seats, charge and invoice)",
            description = "Reservation events cancel the open orders of the reservation; SHOWTIME_CANCELED cancels the "
                    + "open orders and refunds the paid ones (REFUNDED). Spec 026: CHARGE_PAID -> PAID, tickets and "
                    + "e-mail (paid after the order ended -> refund asked to the partner); CHARGE_REFUSED/EXPIRED -> "
                    + "CANCELED; CHARGE_REFUNDED -> refund done; INVOICE_ISSUED -> invoice of the partner; "
                    + "INVOICE_CANCELED -> invoice canceled (spec 018). Repeated eventId -> DUPLICATE")
    @ApiResponse(responseCode = "502", description = "Partner unreachable; deliver again",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Concurrent change (5020); deliver again",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/partner-events", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PartnerEventAckDto partnerEvent(@Valid @RequestBody PartnerEventDto event) {
        return service.onPartnerEvent(event);
    }
}
