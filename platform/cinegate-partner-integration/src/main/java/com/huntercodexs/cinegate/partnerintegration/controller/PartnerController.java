package com.huntercodexs.cinegate.partnerintegration.controller;

import com.huntercodexs.cinegate.partnerintegration.domain.PublicId;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.partnerintegration.domain.IdempotencyKey;
import com.huntercodexs.cinegate.partnerintegration.domain.PartnerScope;
import com.huntercodexs.cinegate.partnerintegration.dto.ChargeDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ChargeRequestDto;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationRequestDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ShowtimeDetailDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ShowtimeDto;
import com.huntercodexs.cinegate.partnerintegration.service.PartnerService;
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
@RequestMapping(path = "${api.prefix}/partners", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Partners", description = "Partner systems (cinemas): showtimes, seats and reservations")
@ApiResponse(responseCode = "404", description = "Partner, showtime or reservation not found",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "403", description = "Partner credential reaching another partner or a reservation",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "502", description = "Partner system failure",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class PartnerController {

    private static final String PARTNER = "/{partnerId:" + PublicId.PATTERN + "}";
    /*the lookahead keeps GET .../showtimes/cinegate-status (ROUTER status check) on the AliveController*/
    private static final String SHOWTIME = "/{showtimeId:(?!cinegate-status$)[A-Za-z0-9-]{1,40}}";
    private static final String RESERVATION = "/{code:[A-Za-z0-9-]{1,64}}";

    @Autowired
    PartnerService service;

    @Operation(summary = "List partners (with partner credentials: only the caller); optionally the cinemas of a "
            + "city and/or state (spec 036)")
    @GetMapping
    public List<PartnerDto> partners(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @Parameter(description = "City of the cinema (case and accents ignored)", example = "Sao Paulo")
            @RequestParam(required = false) String city,
            @Parameter(description = "State (UF) of the cinema", example = "SP")
            @RequestParam(required = false) String state) {
        return service.partners(PartnerScope.fromHeader(scope), city, state);
    }

    @Operation(summary = "The partner identified by the credential (partner Access-Code only)")
    @ApiResponse(responseCode = "403", description = "Not a partner credential",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/me")
    public PartnerDto me(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope) {
        return service.me(PartnerScope.fromHeader(scope));
    }

    @Operation(summary = "List the showtimes of a partner")
    @GetMapping(PARTNER + "/showtimes")
    public List<ShowtimeDto> showtimes(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String partnerId) {
        return service.showtimes(PartnerScope.fromHeader(scope), partnerId);
    }

    @Operation(summary = "Get a showtime with its seats")
    @GetMapping(PARTNER + "/showtimes" + SHOWTIME)
    public ShowtimeDetailDto showtime(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String partnerId, @PathVariable String showtimeId) {
        return service.showtime(PartnerScope.fromHeader(scope), partnerId, showtimeId);
    }

    @Operation(summary = "Reserve seats in the partner system")
    @ApiResponse(responseCode = "201", description = "Seats reserved")
    @ApiResponse(responseCode = "409", description = "Seat unavailable",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "422", description = "Seat not found in the room",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = PARTNER + "/reservations", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationDto> reserve(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @Parameter(description = "Retry-safe key (letters, digits and '-', up to 64): a repeated call returns the "
                    + "same reservation")
            @RequestHeader(value = IdempotencyKey.HEADER, required = false) String idempotencyKey,
            @PathVariable String partnerId, @Valid @RequestBody ReservationRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.reserve(PartnerScope.fromHeader(scope), partnerId,
                request, IdempotencyKey.fromHeader(idempotencyKey)));
    }

    @Operation(summary = "Confirm a reservation (seats sold)")
    @ApiResponse(responseCode = "409", description = "Invalid reservation state",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(PARTNER + "/reservations" + RESERVATION + "/confirm")
    public ReservationDto confirm(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String partnerId, @PathVariable String code) {
        return service.confirm(PartnerScope.fromHeader(scope), partnerId, code);
    }

    @Operation(summary = "Release a reservation (seats available again)")
    @ApiResponse(responseCode = "409", description = "Invalid reservation state",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(PARTNER + "/reservations" + RESERVATION + "/release")
    public ReservationDto release(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String partnerId, @PathVariable String code) {
        return service.release(PartnerScope.fromHeader(scope), partnerId, code);
    }

    @Operation(summary = "Ask the partner to charge a reservation (spec 026): the customer pays in the partner "
            + "checkout (card) or PIX; one charge per reservation, asking again returns it")
    @ApiResponse(responseCode = "201", description = "Charge created (or the existing one)")
    @ApiResponse(responseCode = "409", description = "The reservation cannot be charged",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = PARTNER + "/reservations" + RESERVATION + "/charge", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ChargeDto> requestCharge(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String partnerId, @PathVariable String code, @Valid @RequestBody ChargeRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.requestCharge(PartnerScope.fromHeader(scope),
                partnerId, code, request));
    }

    @Operation(summary = "Read the charge of a reservation in the partner")
    @ApiResponse(responseCode = "404", description = "Charge not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping(PARTNER + "/reservations" + RESERVATION + "/charge")
    public ChargeDto charge(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String partnerId, @PathVariable String code) {
        return service.charge(PartnerScope.fromHeader(scope), partnerId, code);
    }

    @Operation(summary = "Ask the partner to refund the paid charge of a reservation. Idempotent")
    @ApiResponse(responseCode = "409", description = "The charge is not paid",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(PARTNER + "/reservations" + RESERVATION + "/charge/refund")
    public ChargeDto refundCharge(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String scope,
            @PathVariable String partnerId, @PathVariable String code) {
        return service.refundCharge(PartnerScope.fromHeader(scope), partnerId, code);
    }
}
