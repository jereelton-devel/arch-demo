package com.huntercodexs.cinegate.postalcode.service;

import com.huntercodexs.cinegate.postalcode.dto.AddressRequestDto;
import com.huntercodexs.cinegate.postalcode.dto.AddressResponseDto;
import com.huntercodexs.cinegate.postalcode.rules.RulesService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

/**
 * Postal code lookup, always synchronous (spec 023): the address is returned in the same request.
 */
@Service
@Slf4j
public class AddressService {

    @Value("${spring.application.name}")
    String serviceId;

    @Autowired
    RulesService rulesService;

    @Autowired
    SyncService syncService;

    public ResponseEntity<AddressResponseDto> getAddress(AddressRequestDto addressRequestDto) {

        /*Check Module Name Permissions*/
        rulesService.isRulesValid(addressRequestDto.getRulesCode(), serviceId);

        AddressResponseDto addressResponseDto = syncService.runAddressSync(addressRequestDto.getPostalCode());
        return ResponseEntity.status(HttpStatus.OK).body(addressResponseDto);
    }
}
