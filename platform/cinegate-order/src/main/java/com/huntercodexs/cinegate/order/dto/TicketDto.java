package com.huntercodexs.cinegate.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Ticket")
public class TicketDto {
    @Schema(example = "F7")
    private String seat;
    @Schema(example = "TKT-7Q2M9XK4PA")
    private String code;
}
