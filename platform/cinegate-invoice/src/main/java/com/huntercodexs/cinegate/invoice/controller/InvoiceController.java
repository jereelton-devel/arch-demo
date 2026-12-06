package com.huntercodexs.cinegate.invoice.controller;

import com.huntercodexs.cinegate.invoice.domain.PublicId;
import com.huntercodexs.cinegate.invoice.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.invoice.dto.InvoiceRequestDto;
import com.huntercodexs.cinegate.invoice.dto.InvoiceResponseDto;
import com.huntercodexs.cinegate.invoice.service.InvoiceService;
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
@RequestMapping(path = "${api.prefix}/invoices", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Invoices", description = "Invoices of the orders, issued on behalf of the partner (simulated issuer)")
@ApiResponse(responseCode = "400", description = "Invalid data",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class InvoiceController {

    @Autowired
    InvoiceService service;

    @Operation(summary = "Issue the invoice of an order")
    @ApiResponse(responseCode = "201", description = "Invoice issued")
    @ApiResponse(responseCode = "409", description = "The order already has an invoice",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InvoiceResponseDto> issue(@Valid @RequestBody InvoiceRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.issue(request));
    }

    @Operation(summary = "List invoices (optionally of one order)")
    @GetMapping
    public List<InvoiceResponseDto> list(@RequestParam(required = false) String orderId) {
        return service.list(orderId);
    }

    @Operation(summary = "Get a invoice")
    @ApiResponse(responseCode = "404", description = "Invoice not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}")
    public InvoiceResponseDto get(@PathVariable String id) {
        return service.get(id);
    }
}
