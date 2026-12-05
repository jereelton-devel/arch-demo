package com.huntercodexs.cinegate.order.dto.integration;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationReservationRequestDto {
    private String showtimeId;
    private List<String> seats;
}
