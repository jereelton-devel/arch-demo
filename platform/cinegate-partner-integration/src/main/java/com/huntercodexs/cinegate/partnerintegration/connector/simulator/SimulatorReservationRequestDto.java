package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SimulatorReservationRequestDto {
    private Long showtimeId;
    private List<String> seats;
}
