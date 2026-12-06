package com.huntercodexs.cinegate.users.controller;

import com.huntercodexs.cinegate.users.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.users.domain.PublicId;
import com.huntercodexs.cinegate.users.dto.UserRequestDto;
import com.huntercodexs.cinegate.users.dto.UserResponseDto;
import com.huntercodexs.cinegate.users.service.UserService;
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
@RequestMapping(path = "${api.prefix}/users", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Users", description = "Basic personal data of the platform users")
@ApiResponse(responseCode = "400", description = "Invalid data",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class UserController {

    @Autowired
    UserService userService;

    @Operation(summary = "Create a user")
    @ApiResponse(responseCode = "201", description = "User created")
    @ApiResponse(responseCode = "409", description = "Email already registered",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<UserResponseDto> create(@Valid @RequestBody UserRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.create(request));
    }

    @Operation(summary = "List users (optionally filtered by email)")
    @GetMapping
    public List<UserResponseDto> list(@RequestParam(required = false) String email) {
        return userService.list(email);
    }

    @Operation(summary = "Get a user")
    @ApiResponse(responseCode = "404", description = "User not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}")
    public UserResponseDto get(@PathVariable String id) {
        return userService.get(id);
    }

    @Operation(summary = "Update a user")
    @PutMapping(path = "/{id:" + PublicId.PATTERN + "}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public UserResponseDto update(@PathVariable String id, @Valid @RequestBody UserRequestDto request) {
        return userService.update(id, request);
    }

    @Operation(summary = "Delete a user")
    @ApiResponse(responseCode = "204", description = "User deleted")
    @DeleteMapping("/{id:" + PublicId.PATTERN + "}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
