package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Answer of the issuer to the merchant (spec 043). */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Card Authorization")
public class AuthorizationDto {
    private String authorizationCode;
    @Schema(allowableValues = {"APPROVED", "REFUNDED"})
    private String status;
    private BigDecimal amount;
    private String merchantReference;
    @Schema(description = "UTC")
    private LocalDateTime authorizedAt;
    @Schema(description = "UTC")
    private LocalDateTime refundedAt;
}
