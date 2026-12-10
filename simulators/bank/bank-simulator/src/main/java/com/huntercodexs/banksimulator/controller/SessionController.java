package com.huntercodexs.banksimulator.controller;

import com.huntercodexs.banksimulator.config.error.ApiErrorDto;
import com.huntercodexs.banksimulator.dto.LoginRequestDto;
import com.huntercodexs.banksimulator.dto.SessionDto;
import com.huntercodexs.banksimulator.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@RestController
@RequestMapping(path = "${api.prefix}/sessions", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Session", description = "Login of the bank app (spec 042)")
public class SessionController {

    @Autowired
    SessionService service;

    @Operation(summary = "Log in with branch, account and password")
    @ApiResponse(responseCode = "401", description = "Invalid branch, account or password (14001)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "423", description = "Locked by wrong passwords (14002)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public SessionDto login(@Valid @RequestBody LoginRequestDto request) {
        return service.login(request);
    }

    @Operation(summary = "Log out (ends the session of the token)")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        service.logout(authorization);
    }
}
