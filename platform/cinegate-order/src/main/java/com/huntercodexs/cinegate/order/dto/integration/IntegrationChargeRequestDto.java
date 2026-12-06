package com.huntercodexs.cinegate.order.dto.integration;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Charge asked to the partner (spec 026, R2): reservation code, amount, method and deadline only (no personal data, no order id).
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationChargeRequestDto {
    private BigDecimal amount;
    private String method;
    /*ISO-8601 local date-time (UTC)*/
    private String expiresAt;
}
