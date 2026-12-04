package com.huntercodexs.archdemo.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Ticket Type", description = "Ticket type offered by the partner in the showtime")
public class TicketTypeDto {

    @Schema(example = "MEIA_ESTUDANTE")
    private String code;

    @Schema(example = "Meia-entrada estudante")
    private String label;

    @Schema(example = "16.00")
    private BigDecimal price;
}
