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
@Schema(name = "Partner Address", description = "Address of the cinema of the partner (spec 036): public data of the cinema")
public class PartnerAddressDto {
    @Schema(example = "01310-100")
    private String postalCode;
    @Schema(example = "Avenida Paulista")
    private String street;
    @Schema(example = "1000")
    private String number;
    @Schema(example = "Bela Vista")
    private String district;
    @Schema(example = "Sao Paulo")
    private String city;
    @Schema(description = "State (UF)", example = "SP")
    private String state;
}
