package com.huntercodexs.cinegate.users.identity.controller;

import com.huntercodexs.cinegate.users.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.users.domain.PublicId;
import com.huntercodexs.cinegate.users.identity.dto.InvoiceIdentityDto;
import com.huntercodexs.cinegate.users.identity.service.InvoiceIdentityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

/**
 * Routes for other services (spec 016). The ROUTER only lets /internal/ paths through with the internal Access-Code
 * (SYS-INTERNAL).
 */
@RestController
@Tag(name = "Internal", description = "Identity of the customer for the invoice (internal Access-Code only)")
@RequestMapping(path = "${api.prefix}/internal/users", produces = MediaType.APPLICATION_JSON_VALUE)
@ApiResponse(responseCode = "400", description = "Invalid data (2000)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class InternalUserController {

    private final InvoiceIdentityService service;

    public InternalUserController(InvoiceIdentityService service) {
        this.service = service;
    }

    @Operation(summary = "Name and complete CPF of the customer for the invoice of an order",
            description = "Used by CINEGATE-ORDER only when the customer asked for the CPF on the invoice. Each answer "
                    + "is recorded in personal_data_access_log (without the CPF)")
    @ApiResponse(responseCode = "404", description = "User not found (2001)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "The account has no CPF (2011)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}/invoice-identity")
    public InvoiceIdentityDto invoiceIdentity(@PathVariable String id, @RequestParam String orderId,
                                              @RequestHeader(name = "Access-Code", required = false) String accessCode) {
        return service.identity(id, orderId, accessCode);
    }
}
