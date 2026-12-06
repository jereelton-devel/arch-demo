package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SimulatorChargeRequestDto {
    private BigDecimal amount;
    private String method;
    /*ISO-8601 local date-time (UTC), independent of the Jackson date settings*/
    private String expiresAt;
}
