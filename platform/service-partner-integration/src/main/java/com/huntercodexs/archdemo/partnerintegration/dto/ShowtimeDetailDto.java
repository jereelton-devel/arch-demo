package com.huntercodexs.archdemo.partnerintegration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Showtime Detail")
public class ShowtimeDetailDto extends ShowtimeDto {
    private List<SeatDto> seats;
}
