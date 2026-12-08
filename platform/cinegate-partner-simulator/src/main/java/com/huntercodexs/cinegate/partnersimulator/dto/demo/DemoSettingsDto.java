package com.huntercodexs.cinegate.partnersimulator.dto.demo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Demo Settings")
public class DemoSettingsDto {

    @Schema(description = "Hold time of new reservations in seconds (1 to 3600); null = partner.hold-minutes",
            example = "3")
    private Long holdSeconds;

    @Schema(description = "Effective hold time of new reservations, in seconds (answer only)", example = "600",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long effectiveHoldSeconds;

    @Schema(description = "Cinema of the X-Api-Key used (spec 036: one simulator serves several cinemas; answer only)",
            example = "CINE-DEMO", accessMode = Schema.AccessMode.READ_ONLY)
    private String cinemaCode;

    @Schema(description = "Name of the cinema of the X-Api-Key used (answer only)", example = "Cine Demo",
            accessMode = Schema.AccessMode.READ_ONLY)
    private String cinemaName;

    @Schema(description = "District of the cinema of the X-Api-Key used (answer only)", example = "Bela Vista",
            accessMode = Schema.AccessMode.READ_ONLY)
    private String cinemaDistrict;

    @Schema(description = "City of the cinema of the X-Api-Key used (answer only)", example = "São Paulo",
            accessMode = Schema.AccessMode.READ_ONLY)
    private String cinemaCity;

    @Schema(description = "State (UF) of the cinema of the X-Api-Key used (answer only)", example = "SP",
            accessMode = Schema.AccessMode.READ_ONLY)
    private String cinemaState;
}
