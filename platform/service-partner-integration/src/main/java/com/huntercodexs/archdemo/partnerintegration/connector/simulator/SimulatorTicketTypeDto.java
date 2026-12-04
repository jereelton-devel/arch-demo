package com.huntercodexs.archdemo.partnerintegration.connector.simulator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SimulatorTicketTypeDto {
    private String code;
    private String label;
    private BigDecimal price;
}
