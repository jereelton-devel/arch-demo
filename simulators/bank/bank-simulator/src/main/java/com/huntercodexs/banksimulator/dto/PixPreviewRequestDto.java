package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "PIX Preview Request")
public class PixPreviewRequestDto {
    @Schema(description = "PIX \"copia e cola\"", example = "PIX-PARTNER-SIM|<chargeId>|50.00", required = true)
    @NotBlank
    @Size(max = 200)
    private String pixCode;
}
