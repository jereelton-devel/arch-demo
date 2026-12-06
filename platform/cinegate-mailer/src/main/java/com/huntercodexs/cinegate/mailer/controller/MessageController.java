package com.huntercodexs.cinegate.mailer.controller;

import com.huntercodexs.cinegate.mailer.domain.PublicId;
import com.huntercodexs.cinegate.mailer.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.mailer.dto.MessageRequestDto;
import com.huntercodexs.cinegate.mailer.dto.MessageResponseDto;
import com.huntercodexs.cinegate.mailer.service.MessageService;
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
@RequestMapping(path = "${api.prefix}/messages", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Messages", description = "Emails sent to the platform users")
@ApiResponse(responseCode = "400", description = "Invalid data",
        content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
public class MessageController {

    @Autowired
    MessageService service;

    @Operation(summary = "Send an email to a registered user")
    @ApiResponse(responseCode = "201", description = "Email sent")
    @ApiResponse(responseCode = "422", description = "User not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "502", description = "CINEGATE-USERS or SMTP failure",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MessageResponseDto> send(@Valid @RequestBody MessageRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.send(request));
    }

    @Operation(summary = "List sent messages (optionally of one user)")
    @GetMapping
    public List<MessageResponseDto> list(@RequestParam(required = false) String userId) {
        return service.list(userId);
    }

    @Operation(summary = "Get a message")
    @ApiResponse(responseCode = "404", description = "Message not found",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @GetMapping("/{id:" + PublicId.PATTERN + "}")
    public MessageResponseDto get(@PathVariable String id) {
        return service.get(id);
    }
}
