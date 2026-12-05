package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SimulatorSeatDto {
    private String code;
    private String status;
    private String kind;
}
