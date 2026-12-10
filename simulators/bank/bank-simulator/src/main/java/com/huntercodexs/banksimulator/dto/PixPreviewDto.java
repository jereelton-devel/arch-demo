package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Who receives and how much, shown before the customer confirms. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PIX Preview")
public class PixPreviewDto {
    @Schema(example = "Cine Demo")
    private String receiverName;
    private BigDecimal amount;
    @Schema(description = "UTC")
    private LocalDateTime expiresAt;
    @Schema(description = "What the receiver tells about the charge", example = "O Ultimo Algoritmo")
    private String description;
}
