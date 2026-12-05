package com.huntercodexs.cinegate.partnerintegration.controller;

import com.huntercodexs.cinegate.partnerintegration.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.partnerintegration.domain.PartnerScope;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerEventAckDto;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerEventDto;
import com.huntercodexs.cinegate.partnerintegration.service.PartnerEventService;
import com.huntercodexs.cinegate.partnerintegration.webhook.WebhookSignatureVerifier;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Webhook of the partner systems. Reachable only through CINEGATE-ROUTER with a partner Access-Code (which injects
 * X-Partner-Code); the body is read raw, because the HMAC signature covers the exact bytes sent by the partner.
 */
@RestController
@RequestMapping(path = "${api.prefix}/partners/events", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Partner Events", description = "Events sent by the partner systems (signed with HMAC-SHA256)")
public class PartnerEventController {

    @Autowired
    PartnerEventService service;

    @Operation(summary = "Receive a partner event",
            description = "X-Signature = \"sha256=\" + hex(HMAC-SHA256(partner webhook secret, X-Timestamp + \".\" + raw body)); "
                    + "X-Timestamp = epoch seconds, accepted within the tolerance window",
            requestBody = @RequestBody(content = @Content(schema = @Schema(implementation = PartnerEventDto.class))))
    @ApiResponse(responseCode = "202", description = "Event accepted")
    @ApiResponse(responseCode = "200", description = "Event already received (not processed again)")
    @ApiResponse(responseCode = "400", description = "Invalid event (8009)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid signature (8010) or timestamp out of the window (8011)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @ApiResponse(responseCode = "403", description = "Not a partner credential or event of another partner (8008)",
            content = @Content(schema = @Schema(implementation = ApiErrorDto.class)))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PartnerEventAckDto> receive(
            @Parameter(hidden = true) @RequestHeader(value = PartnerScope.HEADER, required = false) String partnerCode,
            @RequestHeader(value = WebhookSignatureVerifier.TIMESTAMP_HEADER, required = false) String timestamp,
            @RequestHeader(value = WebhookSignatureVerifier.SIGNATURE_HEADER, required = false) String signature,
            @org.springframework.web.bind.annotation.RequestBody byte[] body) {
        PartnerEventAckDto ack = service.receive(partnerCode, timestamp, signature, body);
        HttpStatus status = PartnerEventService.ACCEPTED.equals(ack.getStatus()) ? HttpStatus.ACCEPTED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ack);
    }
}
