package com.huntercodexs.cinegate.order.controller;

import com.huntercodexs.cinegate.order.domain.PublicId;
import com.huntercodexs.cinegate.order.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.OrderKey;
import com.huntercodexs.cinegate.order.domain.UserId;
import com.huntercodexs.cinegate.order.dto.OrderCancelRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderPaymentRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderResponseDto;
import com.huntercodexs.cinegate.order.dto.OrderTicketsRequestDto;
import com.huntercodexs.cinegate.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
@RequestMapping(path = "${api.prefix}/orders", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Orders", description = "Ticket orders of the end users (seats reserved in the partner cinema)")
@ApiResponse(responseCode = "400", description = "Invalid data",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class OrderController {

    /*Logged customer, set only by the router (spec 015); absent on operator requests*/
    static final String CUSTOMER = RouterClient.CUSTOMER_HEADER;

    @Autowired
    OrderService service;

    static UserId customerOf(String header) {
        if (header == null) {
            return null;
        }
        if (!PublicId.isValid(header.trim())) {
            throw new IllegalArgumentException("invalid " + CUSTOMER);
        }
        return UserId.of(header.trim());
    }

    @Operation(summary = "Create an order reserving seats of a partner showtime")
    @ApiResponse(responseCode = "201", description = "Order created (RESERVED)")
    @ApiResponse(responseCode = "403", description = "userId is not the logged customer (5021)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Seat unavailable",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "User, partner, showtime or seat not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "502", description = "CINEGATE-USERS or CINEGATE-PARTNER-INTEGRATION failure",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OrderResponseDto> create(
            @Parameter(description = "Retry-safe key (letters, digits and '-', up to 64): a repeated request returns "
                    + "the same order")
            @RequestHeader(value = OrderKey.HEADER, required = false) String idempotencyKey,
            @Parameter(hidden = true) @RequestHeader(value = CUSTOMER, required = false) String customer,
            @Valid @RequestBody OrderRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, idempotencyKey,
                customerOf(customer)));
    }

    @Operation(summary = "Choose the ticket type of every seat (RESERVED only; can be repeated)",
            description = "quantity must be the number of seats; every seat needs exactly one ticket type offered in "
                    + "the showtime. Recomputes the total with the partner prices")
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Reservation expired (5013, order canceled) or order not "
            + "RESERVED (5019)", content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Invalid ticket type or seat (5015), quantity mismatch (5016)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PutMapping(path = "/{id:" + PublicId.PATTERN + "}/tickets", consumes = MediaType.APPLICATION_JSON_VALUE)
    public OrderResponseDto tickets(@Parameter(hidden = true) @RequestHeader(value = CUSTOMER, required = false) String customer,
                                    @PathVariable String id, @Valid @RequestBody OrderTicketsRequestDto request) {
        return service.chooseTickets(id, request, customerOf(customer));
    }

    @Operation(summary = "Confirm the order (ticket types and total locked; idempotent)",
            description = "Checks that the seat reservation is still alive in the partner. Spec 026: the invoice is "
                    + "issued by the partner; the customer informs the CPF for it in the partner checkout")
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Reservation expired (5013, order canceled) or order not "
            + "RESERVED (5019)", content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Ticket types not chosen for every seat (5014)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping("/{id:" + PublicId.PATTERN + "}/confirm")
    public OrderResponseDto confirm(@Parameter(hidden = true) @RequestHeader(value = CUSTOMER, required = false) String customer,
                                    @PathVariable String id) {
        return service.confirm(id, customerOf(customer));
    }

    @Operation(summary = "List orders (optionally of one user; a logged customer only sees its own). With page and "
            + "size (spec 036): one page, newest first, with the headers X-Total-Count and X-Page; without them, all "
            + "orders, oldest first")
    @GetMapping
    public ResponseEntity<List<OrderResponseDto>> list(
            @Parameter(hidden = true) @RequestHeader(value = CUSTOMER, required = false) String customer,
            @RequestParam(required = false) String userId,
            @Parameter(description = "Page (0 = first), spec 036") @RequestParam(required = false) Integer page,
            @Parameter(description = "Page size, 1 to 100 (20 when only page is given)")
            @RequestParam(required = false) Integer size) {
        if (page == null && size == null) {
            return ResponseEntity.ok(service.list(userId, customerOf(customer)));
        }
        OrderService.OrderPage result = service.page(userId, customerOf(customer), page == null ? 0 : page,
                size == null ? 20 : size);
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(result.getTotal()))
                .header("X-Page", String.valueOf(result.getPage()))
                .body(result.getItems());
    }

    @Operation(summary = "Get an order")
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}")
    public OrderResponseDto get(@Parameter(hidden = true) @RequestHeader(value = CUSTOMER, required = false) String customer,
                                @PathVariable String id) {
        return service.get(id, customerOf(customer));
    }

    @Operation(summary = "Pay a CONFIRMED order: the charge is asked to the partner (spec 026)",
            description = "Status PAYMENT_PENDING with charge.checkoutUrl (CREDIT_CARD, DEBIT_CARD) or charge.pixQrCode (PIX), "
                    + "valid until the reservation ends: the customer pays in the partner environment. The partner "
                    + "tells the result (PAID with tickets and e-mail, or CANCELED PAYMENT_REFUSED/EXPIRED). Asking "
                    + "again on a PAYMENT_PENDING order returns the same charge")
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "The order cannot be paid (not CONFIRMED, 5010) or the "
            + "reservation expired (5013)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "502", description = "CINEGATE-PARTNER-INTEGRATION failure",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/{id:" + PublicId.PATTERN + "}/pay", consumes = MediaType.APPLICATION_JSON_VALUE)
    public OrderResponseDto pay(@Parameter(hidden = true) @RequestHeader(value = CUSTOMER, required = false) String customer,
                                @PathVariable String id, @Valid @RequestBody OrderPaymentRequestDto payment) {
        return service.pay(id, payment, customerOf(customer));
    }

    @Operation(summary = "Cancel an order: before paying (RESERVED or CONFIRMED; releases the seats in the partner) or "
            + "a PAID order within the cancellation window, with a reason (spec 033; REFUNDED, refund asked to the "
            + "partner)")
    @ApiResponse(responseCode = "400", description = "Reason missing or invalid for a PAID order (5000)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "404", description = "Order not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "The order cannot be canceled (5007) or the cancellation window "
            + "is over (5028)", content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping("/{id:" + PublicId.PATTERN + "}/cancel")
    public OrderResponseDto cancel(@Parameter(hidden = true) @RequestHeader(value = CUSTOMER, required = false) String customer,
                                   @PathVariable String id,
                                   @Valid @RequestBody(required = false) OrderCancelRequestDto request) {
        return service.cancel(id, request, customerOf(customer));
    }
}
