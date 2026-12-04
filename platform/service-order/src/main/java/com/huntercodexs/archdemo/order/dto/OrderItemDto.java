package com.huntercodexs.archdemo.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Order Item", description = "Seat with the ticket type chosen and its price")
public class OrderItemDto {

    @Schema(example = "F7")
    private String seat;

    @Schema(example = "MEIA_ESTUDANTE")
    private String ticketType;

    @Schema(example = "16.00")
    private BigDecimal price;
}
