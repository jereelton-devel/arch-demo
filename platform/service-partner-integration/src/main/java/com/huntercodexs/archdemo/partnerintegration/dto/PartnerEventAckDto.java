package com.huntercodexs.archdemo.partnerintegration.dto;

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

    @Schema(description = "ACCEPTED (new event, 202) or DUPLICATE (already received, 200)", example = "ACCEPTED")
    private String status;
}
