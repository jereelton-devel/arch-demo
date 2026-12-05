package com.huntercodexs.cinegate.partnerintegration.invoice;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Buyer of the invoice (spec 016): masked CPF in the list, complete only in the invoice detail of the issuing partner.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(name = "Partner Invoice Buyer")
public class InvoiceBuyerDto {

    @Schema(example = "Maria Souza")
    private String name;

    @Schema(description = "CPF: masked in the list, complete in the detail", example = "52998224725")
    private String document;

    /*no personal data in logs*/
    @Override
    public String toString() {
        return "InvoiceBuyerDto(***)";
    }
}
