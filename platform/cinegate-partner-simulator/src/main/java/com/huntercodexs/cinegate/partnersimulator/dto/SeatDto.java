package com.huntercodexs.cinegate.partnersimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Seat")
public class SeatDto {

    @Schema(example = "F7")
    private String code;

    @Schema(example = "AVAILABLE", allowableValues = {"AVAILABLE", "RESERVED", "SOLD"})
    private String status;

    @Schema(description = "Informational", example = "STANDARD", allowableValues = {"STANDARD", "WHEELCHAIR", "COMPANION"})
    private String kind;
}
