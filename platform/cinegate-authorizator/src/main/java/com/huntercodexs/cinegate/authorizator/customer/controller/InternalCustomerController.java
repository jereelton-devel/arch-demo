package com.huntercodexs.cinegate.authorizator.customer.controller;

import com.huntercodexs.cinegate.authorizator.customer.model.PublicId;
import com.huntercodexs.cinegate.authorizator.config.cinegate.AliveService;
import com.huntercodexs.cinegate.authorizator.customer.dto.CustomerCredentialRequestDto;
import com.huntercodexs.cinegate.authorizator.customer.dto.CustomerCredentialResponseDto;
import com.huntercodexs.cinegate.authorizator.customer.service.CustomerCredentialService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * Customer credentials for CINEGATE-USERS (spec 015). Internal route: the ROUTER only accepts the SYS-INTERNAL
 * Access-Code on /internal/.
 */
@RestController
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
public class InternalCustomerController {

    private final CustomerCredentialService service;
    private final AliveService aliveService;

    public InternalCustomerController(CustomerCredentialService service, AliveService aliveService) {
        this.service = service;
        this.aliveService = aliveService;
    }

    @PostMapping(path = "${api.prefix}/internal/customers", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CustomerCredentialResponseDto> create(@Valid @RequestBody CustomerCredentialRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PostMapping("${api.prefix}/internal/customers/{userId:" + PublicId.PATTERN + "}/activate")
    public CustomerCredentialResponseDto activate(@PathVariable String userId) {
        return service.activate(userId);
    }

    @DeleteMapping("${api.prefix}/internal/customers/{userId:" + PublicId.PATTERN + "}")
    public ResponseEntity<Void> delete(@PathVariable String userId) {
        service.delete(userId);
        return ResponseEntity.noContent().build();
    }

    /*Service status checked by CINEGATE-ROUTER before forwarding the internal routes*/
    @GetMapping(path = "${api.prefix}/internal/**/cinegate-status", produces = MediaType.TEXT_PLAIN_VALUE)
    public String status(HttpServletRequest request) {
        return aliveService.alive(request);
    }
}
