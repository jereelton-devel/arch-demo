package com.huntercodexs.cinegate.partnerintegration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Partner", description = "Partner (cinema operator). URL and credentials are never exposed")
public class PartnerDto {
    @Schema(description = "Public id (UUID, spec 025)")
    private String id;
    @Schema(example = "CINE-DEMO")
    private String code;
    @Schema(example = "Cine Demo")
    private String name;

    @Schema(description = "Address of the cinema (spec 036); null when the partner has none yet")
    private PartnerAddressDto address;

    public PartnerDto(String id, String code, String name) {
        this(id, code, name, null);
    }
}
