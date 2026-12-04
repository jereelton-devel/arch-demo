package com.huntercodexs.archdemo.authorizator.customer.controller;

import com.huntercodexs.archdemo.authorizator.config.archdemo.AliveService;
import com.huntercodexs.archdemo.authorizator.customer.dto.CustomerCredentialRequestDto;
import com.huntercodexs.archdemo.authorizator.customer.dto.CustomerCredentialResponseDto;
import com.huntercodexs.archdemo.authorizator.customer.service.CustomerCredentialService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * Customer credentials for SERVICE-USERS (spec 015). Internal route: the ROUTER only accepts the SYS-INTERNAL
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

    @PostMapping("${api.prefix}/internal/customers/{userId:[0-9]+}/activate")
    public CustomerCredentialResponseDto activate(@PathVariable Long userId) {
        return service.activate(userId);
    }

    @DeleteMapping("${api.prefix}/internal/customers/{userId:[0-9]+}")
    public ResponseEntity<Void> delete(@PathVariable Long userId) {
        service.delete(userId);
        return ResponseEntity.noContent().build();
    }

    /*Service status checked by SERVICE-ROUTER before forwarding the internal routes*/
    @GetMapping(path = "${api.prefix}/internal/**/arch-demo-status", produces = MediaType.TEXT_PLAIN_VALUE)
    public String status(HttpServletRequest request) {
        return aliveService.alive(request);
    }
}
