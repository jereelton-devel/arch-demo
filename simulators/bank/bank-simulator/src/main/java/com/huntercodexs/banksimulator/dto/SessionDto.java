package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Session")
public class SessionDto {
    @Schema(description = "Send as Authorization: Bearer <token>")
    private String token;
    @Schema(description = "UTC")
    private LocalDateTime expiresAt;
    private String holderName;
}
