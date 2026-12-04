package com.huntercodexs.cinegate.partnerintegration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Reservation")
public class ReservationDto {
    private String code;
    private String showtimeId;
    private List<String> seats;
    @Schema(example = "RESERVED", allowableValues = {"RESERVED", "CONFIRMED", "RELEASED", "EXPIRED"})
    private String status;

    @Schema(description = "End of the partner hold time (UTC); after it the seats are available again")
    private LocalDateTime expiresAt;
}
