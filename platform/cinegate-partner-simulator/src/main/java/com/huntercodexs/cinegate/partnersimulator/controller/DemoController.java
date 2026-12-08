package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import com.huntercodexs.cinegate.partnersimulator.dto.demo.ShowtimeMediaDto;
import com.huntercodexs.cinegate.partnersimulator.service.BackOfficeService;
import com.huntercodexs.cinegate.partnersimulator.service.ChargeService;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import com.huntercodexs.cinegate.partnersimulator.dto.backoffice.BackOfficeChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.backoffice.BackOfficeReservationDto;
import com.huntercodexs.cinegate.partnersimulator.dto.demo.DemoChargePaymentDto;
import com.huntercodexs.cinegate.partnersimulator.dto.ChargeDto;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.demo.DemoSettings;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultOperation;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultRegistry;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.dto.ShowtimeDetailDto;
import com.huntercodexs.cinegate.partnersimulator.dto.demo.DemoEventRequestDto;
import com.huntercodexs.cinegate.partnersimulator.dto.demo.DemoEventResultDto;
import com.huntercodexs.cinegate.partnersimulator.dto.demo.DemoSettingsDto;
import com.huntercodexs.cinegate.partnersimulator.dto.demo.DemoShowtimeRequestDto;
import com.huntercodexs.cinegate.partnersimulator.dto.demo.FaultDto;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PlatformNotifier;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import com.huntercodexs.cinegate.partnersimulator.service.ShowtimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Demo controls of the simulated partner (spec 022): create showtimes, inject faults in the operations the platform
 * calls, change the reservation hold time, expire reservations now and send perturbed events. Only in the simulator,
 * behind X-Api-Key, and disabled with partner.demo.controls-enabled=false (403 9010). State in memory.
 */
@Slf4j
@RestController
@RequestMapping(path = "${api.prefix}/demo", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Demo Controls", description = "Scenario tests: showtimes, faults, hold time and events (spec 022)")
@ApiResponse(responseCode = "401", description = "Invalid or missing X-Api-Key",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "403", description = "Demo controls disabled",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class DemoController {

    private static final String DEFAULT_TITLE = "Demo Movie";
    private static final String DEFAULT_ROOM = "Demo Room";
    private static final BigDecimal DEFAULT_PRICE = new BigDecimal("30.00");
    private static final int DEFAULT_ROWS = 5;
    private static final int DEFAULT_SEATS_PER_ROW = 8;

    @Autowired
    ShowtimeService showtimes;

    @Autowired
    ReservationService reservations;

    @Autowired
    ChargeService charges;

    @Autowired
    BackOfficeService backOffice;

    @Autowired
    FaultRegistry faults;

    @Autowired
    DemoSettings settings;

    @Autowired
    PlatformNotifier notifier;

    @Autowired
    Clock clock;

    @Value("${partner.demo.controls-enabled:true}")
    boolean enabled;

    @Operation(summary = "Create a showtime (fresh seats for a scenario)")
    @PostMapping(path = "/showtimes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ShowtimeDetailDto> createShowtime(@Valid @RequestBody DemoShowtimeRequestDto request) {
        ensureEnabled();
        LocalDateTime startsAt = request.getStartsAt() != null ? request.getStartsAt().withNano(0)
                : LocalDate.now(clock).plusDays(1).atTime(LocalTime.of(20, 0));
        ShowtimeDetailDto showtime = showtimes.create(
                orDefault(request.getMovieTitle(), DEFAULT_TITLE),
                orDefault(request.getRoom(), DEFAULT_ROOM),
                startsAt,
                request.getDurationMinutes() == null ? ShowtimeEntity.DEFAULT_DURATION_MINUTES
                        : request.getDurationMinutes(),
                Money.of(request.getPrice() == null ? DEFAULT_PRICE : request.getPrice()),
                RoomLayout.of(request.getRows() == null ? DEFAULT_ROWS : request.getRows(),
                        request.getSeatsPerRow() == null ? DEFAULT_SEATS_PER_ROW : request.getSeatsPerRow()),
                request.getPosterUrl(), request.getBannerUrl(), request.getMovie());
        log.info("Demo showtime created: " + showtime.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(showtime);
    }

    @Operation(summary = "Change the poster and the banner of a showtime (spec 036; null or blank = none)")
    @ApiResponse(responseCode = "400", description = "Invalid media URL (9022)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PutMapping(path = "/showtimes/{id:\\d{1,18}}/media", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ShowtimeDetailDto updateMedia(@PathVariable Long id, @Valid @RequestBody ShowtimeMediaDto request) {
        ensureEnabled();
        return showtimes.updateMedia(id, request.getPosterUrl(), request.getBannerUrl());
    }

    @Operation(summary = "Change the movie sheet of a showtime (spec 036, R14; every field optional, empty = none)")
    @ApiResponse(responseCode = "400", description = "Invalid movie details (9023)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PutMapping(path = "/showtimes/{id:\\d{1,18}}/movie", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ShowtimeDetailDto updateMovie(@PathVariable Long id, @RequestBody MovieDetailsDto request) {
        ensureEnabled();
        return showtimes.updateMovie(id, request);
    }

    @Operation(summary = "List the injected faults")
    @GetMapping("/faults")
    public List<FaultDto> listFaults() {
        ensureEnabled();
        return faults.list().stream().map(FaultDto::of).collect(Collectors.toList());
    }

    @Operation(summary = "Inject a fault in an operation (replaces the previous fault of the operation)")
    @PutMapping(path = "/faults", consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<FaultDto> putFault(@Valid @RequestBody FaultDto request) {
        ensureEnabled();
        faults.put(request.toFault());
        log.info("Demo fault injected: " + request.getOperation() + " " + request.getMode());
        return listFaults();
    }

    @Operation(summary = "Remove every injected fault (the partner works normally again)")
    @DeleteMapping("/faults")
    public ResponseEntity<Void> clearFaults() {
        ensureEnabled();
        faults.clear();
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove the injected fault of one operation")
    @DeleteMapping("/faults/{operation}")
    public ResponseEntity<Void> clearFault(@PathVariable FaultOperation operation) {
        ensureEnabled();
        faults.clear(operation);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Read the demo settings")
    @GetMapping("/settings")
    public DemoSettingsDto getSettings() {
        ensureEnabled();
        DemoSettingsDto dto = new DemoSettingsDto();
        dto.setHoldSeconds(settings.holdSeconds());
        dto.setEffectiveHoldSeconds(settings.hold().getSeconds());
        if (TenantContext.current() != null) {
            dto.setCinemaCode(TenantContext.current().getCode());
            dto.setCinemaName(TenantContext.current().getName());
            dto.setCinemaDistrict(TenantContext.current().getDistrict());
            dto.setCinemaCity(TenantContext.current().getCity());
            dto.setCinemaState(TenantContext.current().getState());
        }
        return dto;
    }

    @Operation(summary = "Change the demo settings (holdSeconds null = back to the default)")
    @PutMapping(path = "/settings", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DemoSettingsDto putSettings(@RequestBody DemoSettingsDto request) {
        ensureEnabled();
        settings.holdSeconds(request.getHoldSeconds());
        return getSettings();
    }

    @Operation(summary = "Expire now the reservations whose hold time is over (same as the expiration job); the "
            + "platform is notified (RESERVATION_EXPIRED)")
    @PostMapping("/expirations")
    public ExpirationResult expireNow() {
        ensureEnabled();
        int expired = 0;
        for (String code : reservations.dueReservationCodes()) {
            try {
                if (reservations.expire(code)) {
                    expired++;
                }
            } catch (RuntimeException e) {
                log.warn("Reservation " + code + " not expired: " + e.getMessage());
            }
        }
        return new ExpirationResult(expired);
    }

    @Operation(summary = "Recent events sent to the platform, newest first")
    @GetMapping("/events")
    public List<PartnerEvent> recentEvents() {
        ensureEnabled();
        return notifier.recent();
    }

    @Operation(summary = "Send a recent event again, with the same eventId (duplicate)")
    @ApiResponse(responseCode = "404", description = "Event not found among the recent events",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping("/events/{eventId:[A-Za-z0-9-]{1,64}}/replay")
    public DemoEventResultDto replay(@PathVariable String eventId) {
        ensureEnabled();
        PartnerEvent event = notifier.recent(eventId).orElseThrow(() -> new ApiException(ApiError.EVENT_NOT_FOUND));
        return send(event, true, 0);
    }

    @Operation(summary = "Send any event once (chosen eventId, old occurredAt, wrong signature or shifted timestamp)")
    @PostMapping(path = "/events", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DemoEventResultDto sendEvent(@Valid @RequestBody DemoEventRequestDto request) {
        ensureEnabled();
        PartnerEvent event = PartnerEvent.custom(request.getEventId(), request.getType(), occurredAt(request),
                request.getShowtimeId(), request.getReservationCode(),
                request.getSeats() == null ? null : Collections.unmodifiableList(request.getSeats()))
                .fromTenant(TenantContext.code());
        return send(event, !Boolean.FALSE.equals(request.getValidSignature()),
                request.getTimestampSkewSeconds() == null ? 0 : request.getTimestampSkewSeconds());
    }

    @Operation(summary = "The customer pays (APPROVED) or is refused (REFUSED) in the partner checkout/PIX (spec 026); "
            + "the platform is notified (CHARGE_PAID / CHARGE_REFUSED)")
    @ApiResponse(responseCode = "404", description = "Charge not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "409", description = "Charge no longer pending or expired",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = "/charges/{chargeId:[A-Za-z0-9-]{1,64}}/pay", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ChargeDto payCharge(@PathVariable String chargeId, @Valid @RequestBody DemoChargePaymentDto request) {
        ensureEnabled();
        return charges.pay(chargeId, "APPROVED".equals(request.getOutcome()),
                !Boolean.FALSE.equals(request.getIssueInvoice()), Boolean.TRUE.equals(request.getLate()));
    }

    @Operation(summary = "Back-office: recent reservations (newest first), with the charge of each one (spec 034). "
            + "A read of the partner back-office: also with the demo controls disabled")
    @GetMapping("/reservations")
    public List<BackOfficeReservationDto> reservations(@RequestParam(required = false) Long showtimeId,
                                                       @RequestParam(required = false) Integer limit) {
        return backOffice.reservations(showtimeId, limit);
    }

    @Operation(summary = "Back-office: recent charges (newest first), optionally by status (spec 034). A read of the "
            + "partner back-office: also with the demo controls disabled")
    @GetMapping("/charges")
    public List<BackOfficeChargeDto> charges(@RequestParam(required = false) ChargeStatus status,
                                             @RequestParam(required = false) Integer limit) {
        return backOffice.charges(status, limit);
    }

    @Operation(summary = "The partner issues the invoice of a paid charge (INVOICE_ISSUED). Idempotent")
    @PostMapping("/charges/{chargeId:[A-Za-z0-9-]{1,64}}/invoice")
    public ChargeDto issueInvoice(@PathVariable String chargeId) {
        ensureEnabled();
        return charges.issueInvoice(chargeId);
    }

    private DemoEventResultDto send(PartnerEvent event, boolean validSignature, long timestampSkewSeconds) {
        PlatformNotifier.Delivery delivery = notifier.sendOnce(event, validSignature, timestampSkewSeconds);
        DemoEventResultDto dto = new DemoEventResultDto();
        dto.setEvent(event);
        dto.setDelivered(delivery.isDelivered());
        dto.setPlatformStatus(delivery.getPlatformStatus());
        dto.setPlatformBody(delivery.getPlatformBody());
        return dto;
    }

    private Instant occurredAt(DemoEventRequestDto request) {
        if (request.getOccurredAt() == null) {
            return clock.instant();
        }
        try {
            return Instant.parse(request.getOccurredAt());
        } catch (DateTimeParseException e) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [occurredAt]");
        }
    }

    private void ensureEnabled() {
        if (!enabled) {
            throw new ApiException(ApiError.DEMO_CONTROLS_DISABLED);
        }
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    /** Answer of POST /demo/expirations. */
    @lombok.Value
    public static class ExpirationResult {
        int expired;
    }
}
