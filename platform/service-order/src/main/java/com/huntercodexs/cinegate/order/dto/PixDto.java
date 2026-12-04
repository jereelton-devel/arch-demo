package com.huntercodexs.cinegate.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PIX", description = "PIX to pay (status PAYMENT_PENDING)")
public class PixDto {

    @Schema(description = "Payload to pay (copia e cola)")
    private String qrCode;

    @Schema(description = "Until when the PIX can be paid (UTC)")
    private LocalDateTime expiresAt;
}
