package com.huntercodexs.archdemo.partnersimulator.controller;

import com.huntercodexs.archdemo.partnersimulator.config.error.ApiErrorDto;
import com.huntercodexs.archdemo.partnersimulator.dto.BoxOfficeSaleRequestDto;
import com.huntercodexs.archdemo.partnersimulator.dto.ShowtimeDetailDto;
import com.huntercodexs.archdemo.partnersimulator.dto.ShowtimeDto;
import com.huntercodexs.archdemo.partnersimulator.service.ShowtimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping(path = "${api.prefix}/showtimes", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Showtimes", description = "Partner catalog (simulated): showtimes, ticket types and seat map")
@ApiResponse(responseCode = "401", description = "Invalid or missing X-Api-Key",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
@ApiResponse(responseCode = "404", description = "Showtime not found",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class ShowtimeController {

    private static final String ID = "/{id:[0-9]+}";

    @Autowired
    ShowtimeService service;

    @Operation(summary = "List showtimes")
    @GetMapping
    public List<ShowtimeDto> list() {
        return service.list();
    }

    @Operation(summary = "Get a showtime with its ticket types and seats")
    @GetMapping(ID)
    public ShowtimeDetailDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @Operation(summary = "Demo: sale at the partner box office (outside the platform); the platform is notified "
            + "(SEATS_CHANGED)")
    @ApiResponse(responseCode = "409", description = "Seat unavailable or showtime canceled",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(path = ID + "/box-office-sales", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ShowtimeDetailDto sellAtBoxOffice(@PathVariable Long id, @Valid @RequestBody BoxOfficeSaleRequestDto request) {
        return service.sellAtBoxOffice(id, request.getSeats());
    }

    @Operation(summary = "Demo: the partner cancels the showtime; open reservations are released and the platform "
            + "is notified (SHOWTIME_CANCELED). Idempotent")
    @PostMapping(ID + "/cancel")
    public ShowtimeDto cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
