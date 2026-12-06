package com.huntercodexs.cinegate.invoice.controller;

import com.huntercodexs.cinegate.invoice.domain.PublicId;
import com.huntercodexs.cinegate.invoice.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.invoice.dto.InvoiceResponseDto;
import com.huntercodexs.cinegate.invoice.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Invoice with the complete buyer for the issuing partner (spec 016, R6). Called by CINEGATE-PARTNER-INTEGRATION with
 * the internal account; the ROUTER only lets /internal/ paths through with the internal Access-Code (SYS-INTERNAL).
 */
@RestController
@Tag(name = "Internal", description = "Invoice of the issuing partner, complete buyer (internal Access-Code only)")
@RequestMapping(path = "${api.prefix}/internal/invoices", produces = MediaType.APPLICATION_JSON_VALUE)
@ApiResponse(responseCode = "400", description = "Invalid data (7000)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class InternalInvoiceController {

    @Autowired
    InvoiceService service;

    @Operation(summary = "Invoices issued on behalf of the partner (optionally of one order), buyer CPF masked")
    @GetMapping
    public List<InvoiceResponseDto> list(@RequestParam String partnerId, @RequestParam(required = false) String orderId) {
        return service.listForPartner(partnerId, orderId);
    }

    @Operation(summary = "Invoice issued on behalf of the partner, with the complete buyer CPF",
            description = "Invoice of another partner -> 7001 (as if it did not exist). Each answer with a buyer is "
                    + "recorded in personal_data_access_log (without the CPF)")
    @ApiResponse(responseCode = "404", description = "Invoice not found for this partner (7001)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}/full")
    public InvoiceResponseDto full(@PathVariable String id, @RequestParam String partnerId,
                                   @RequestHeader(name = "Access-Code", required = false) String accessCode) {
        return service.getForPartner(id, partnerId, accessCode);
    }
}
