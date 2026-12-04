package com.huntercodexs.archdemo.order.dto.integration;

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
public class IntegrationReservationDto {
    private String code;
    private List<String> seats;
    private String status;
    private LocalDateTime expiresAt;
}
