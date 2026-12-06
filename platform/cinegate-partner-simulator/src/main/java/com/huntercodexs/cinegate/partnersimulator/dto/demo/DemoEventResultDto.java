package com.huntercodexs.cinegate.partnersimulator.dto.demo;

import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Demo Event Result")
public class DemoEventResultDto {

    private PartnerEvent event;

    @Schema(description = "The platform accepted the event (2xx)")
    private boolean delivered;

    @Schema(description = "HTTP status answered by the platform (0 = not reached)", example = "200")
    private int platformStatus;

    @Schema(description = "Body answered by the platform")
    private String platformBody;
}
