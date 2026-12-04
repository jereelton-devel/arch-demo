package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SimulatorReservationDto {
    private String code;
    private String showtimeId;
    private List<String> seats;
    private String status;
    private LocalDateTime expiresAt;
}
