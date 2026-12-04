package com.huntercodexs.archdemo.partnerintegration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Ticket Type", description = "Ticket type and price defined by the partner")
public class TicketTypeDto {

    @Schema(example = "MEIA_ESTUDANTE")
    private String code;

    @Schema(example = "Meia-entrada estudante")
    private String label;

    @Schema(description = "Price of one ticket of this type (BRL)", example = "16.00")
    private BigDecimal price;
}
