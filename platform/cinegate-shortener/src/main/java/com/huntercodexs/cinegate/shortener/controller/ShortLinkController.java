package com.huntercodexs.cinegate.shortener.controller;

import com.huntercodexs.cinegate.shortener.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.shortener.dto.ShortLinkRequestDto;
import com.huntercodexs.cinegate.shortener.dto.ShortLinkResponseDto;
import com.huntercodexs.cinegate.shortener.service.ShortLinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * Creation of short links by the other services (spec 041). The ROUTER only lets /internal/ paths through with the
 * internal Access-Code (SYS-INTERNAL). There is no route to read or list the links: the target only leaves the service
 * by the redirect of /s/{code}.
 */
@RestController
@Tag(name = "Internal", description = "Short links for the links sent to the users (internal Access-Code only)")
@RequestMapping(path = "${api.prefix}/internal/short-links", produces = MediaType.APPLICATION_JSON_VALUE)
public class ShortLinkController {

    private final ShortLinkService service;

    public ShortLinkController(ShortLinkService service) {
        this.service = service;
    }

    @Operation(summary = "Create a short link",
            description = "Each call creates a new code. The link is resolved by the public path /s/{code} of the "
                    + "ROUTER until it expires (not single use)")
    @ApiResponse(responseCode = "201", description = "Short link created")
    @ApiResponse(responseCode = "400", description = "Invalid data (13000), target not allowed (13001) or invalid "
            + "validity (13002)", content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "500", description = "No unique code could be generated (13003)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ShortLinkResponseDto create(@Valid @RequestBody ShortLinkRequestDto request) {
        return service.create(request);
    }
}
