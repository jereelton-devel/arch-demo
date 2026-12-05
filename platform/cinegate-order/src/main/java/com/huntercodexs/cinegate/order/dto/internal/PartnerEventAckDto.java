package com.huntercodexs.cinegate.order.dto.internal;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Partner Event Ack")
public class PartnerEventAckDto {

    private String eventId;

    @Schema(allowableValues = {"PROCESSED", "DUPLICATE"})
    private String status;

    @Schema(description = "Orders changed by the event")
    private int orders;
}
