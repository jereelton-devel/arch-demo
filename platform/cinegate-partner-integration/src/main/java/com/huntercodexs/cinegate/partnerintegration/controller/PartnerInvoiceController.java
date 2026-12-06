package com.huntercodexs.cinegate.partnerintegration.controller;

import com.huntercodexs.cinegate.partnerintegration.domain.PublicId;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.partnerintegration.domain.PartnerScope;
import com.huntercodexs.cinegate.partnerintegration.invoice.PartnerInvoiceDto;
import com.huntercodexs.cinegate.partnerintegration.invoice.PartnerInvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Invoices issued on behalf of the calling partner (spec 016, R6). Partner Access-Code only.
 */
@RestController
@RequestMapping(path = "${api.prefix}/partners/me/invoices", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Partner invoices", description = "Invoices issued on behalf of the calling partner (partner credential)")
@ApiResponse(responseCode = "403", description = "Not a partner credential (8008)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "502", description = "CINEGATE-INVOICE failure (8013)",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class PartnerInvoiceController {

    private final PartnerInvoiceService service;

    public PartnerInvoiceController(PartnerInvoiceService service) {
        this.service = service;
    }

    @Operation(summary = "List the invoices of the partner (optionally of one order); buyer CPF masked")
    @GetMapping
    public List<PartnerInvoiceDto> list(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @RequestParam(required = false) String orderId) {
        return service.list(PartnerScope.fromHeader(scope), orderId);
    }

    @Operation(summary = "Invoice of the partner with the complete buyer (\"CPF na nota\")",
            description = "The partner is the issuer of the invoice; each access is recorded by CINEGATE-INVOICE")
    @ApiResponse(responseCode = "404", description = "Invoice not found for this partner (8012)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}")
    public PartnerInvoiceDto get(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String id) {
        return service.get(PartnerScope.fromHeader(scope), id);
    }
}
