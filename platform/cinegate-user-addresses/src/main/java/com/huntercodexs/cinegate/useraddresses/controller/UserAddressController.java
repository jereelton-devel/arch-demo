package com.huntercodexs.cinegate.useraddresses.controller;

import com.huntercodexs.cinegate.useraddresses.domain.PublicId;
import com.huntercodexs.cinegate.useraddresses.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressRequestDto;
import com.huntercodexs.cinegate.useraddresses.dto.UserAddressResponseDto;
import com.huntercodexs.cinegate.useraddresses.service.UserAddressService;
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
@RequestMapping(path = "${api.prefix}/addresses", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "User Addresses", description = "Addresses of the platform users (filled from the postal code)")
@ApiResponse(responseCode = "400", description = "Invalid data",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class UserAddressController {

    @Autowired
    UserAddressService service;

    @Operation(summary = "Create an address for a user")
    @ApiResponse(responseCode = "201", description = "Address created")
    @ApiResponse(responseCode = "422", description = "User or postal code not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "502", description = "CINEGATE-USERS or CINEGATE-POSTAL-CODE failure",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserAddressResponseDto> create(@Valid @RequestBody UserAddressRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @Operation(summary = "List addresses (optionally of one user)")
    @GetMapping
    public List<UserAddressResponseDto> list(@RequestParam(required = false) String userId) {
        return service.list(userId);
    }

    @Operation(summary = "Get an address")
    @ApiResponse(responseCode = "404", description = "Address not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}")
    public UserAddressResponseDto get(@PathVariable String id) {
        return service.get(id);
    }

    @Operation(summary = "Delete an address")
    @ApiResponse(responseCode = "204", description = "Address deleted")
    @DeleteMapping("/{id:" + PublicId.PATTERN + "}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
