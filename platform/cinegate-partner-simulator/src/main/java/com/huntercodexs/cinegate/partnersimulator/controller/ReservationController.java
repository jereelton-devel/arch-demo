package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeRequestDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ReservationRequestDto;
import com.huntercodexs.cinegate.partnersimulator.service.ChargeService;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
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
import java.util.regex.Pattern;

@RestController
@RequestMapping(path = "${api.prefix}/reservations", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Reservations", description = "Seat reservations made by the platform (simulated partner)")
@ApiResponse(responseCode = "401", description = "Invalid or missing X-Api-Key",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "409", description = "Seat unavailable, invalid reservation state, reservation expired, "
        + "Idempotency-Key reused or showtime canceled",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class ReservationController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final Pattern IDEMPOTENCY_KEY_FORMAT = Pattern.compile("[A-Za-z0-9-]{1,64}");
    private static final String CODE = "/{code:[A-Za-z0-9-]{1,64}}";

    @Autowired
    ReservationService service;

    @Autowired
    ChargeService charges;

    @Operation(summary = "Reserve seats of a showtime (held until expiresAt)")
    @ApiResponse(responseCode = "201", description = "Seats reserved (or the same reservation, for a repeated "
            + "Idempotency-Key)")
    @ApiResponse(responseCode = "422", description = "Seat not found in the room",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationDto> reserve(
            @Parameter(description = "Retry-safe key (letters, digits and '-', up to 64)")
            @RequestHeader(value = IDEMPOTENCY_KEY, required = false) String idempotencyKey,
            @Valid @RequestBody ReservationRequestDto request) {
        if (idempotencyKey != null && !IDEMPOTENCY_KEY_FORMAT.matcher(idempotencyKey).matches()) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [" + IDEMPOTENCY_KEY + "]");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(service.reserve(request, idempotencyKey));
    }

    @Operation(summary = "Confirm a reservation (seats sold). Idempotent")
    @PostMapping(CODE + "/confirm")
    public ReservationDto confirm(@PathVariable String code) {
        return service.confirm(code);
    }

    @Operation(summary = "Release a reservation (seats available again). Idempotent")
    @PostMapping(CODE + "/release")
    public ReservationDto release(@PathVariable String code) {
        return service.release(code);
    }

    @Operation(summary = "Demo: the partner releases a reservation on its own side (box office); the platform is "
            + "notified (RESERVATION_RELEASED)")
    @PostMapping(CODE + "/box-office-release")
    public ReservationDto releaseAtBoxOffice(@PathVariable String code) {
        return service.releaseAtBoxOffice(code);
    }

    @Operation(summary = "Charge a held reservation (spec 026): the customer pays in the partner checkout (card) or "
            + "PIX; paying sells the seats. One charge per reservation: asking again returns it")
    @ApiResponse(responseCode = "201", description = "Charge created (or the existing one)")
    @PostMapping(path = CODE + "/charge", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ChargeDto> charge(@PathVariable String code, @Valid @RequestBody ChargeRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(charges.request(code, request));
    }

    @Operation(summary = "Read the charge of a reservation")
    @ApiResponse(responseCode = "404", description = "Reservation or charge not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping(CODE + "/charge")
    public ChargeDto readCharge(@PathVariable String code) {
        return charges.get(code);
    }

    @Operation(summary = "Refund the paid charge of a reservation (CHARGE_REFUNDED). Idempotent")
    @PostMapping(CODE + "/charge/refund")
    public ChargeDto refund(@PathVariable String code) {
        return charges.refund(code);
    }
}
