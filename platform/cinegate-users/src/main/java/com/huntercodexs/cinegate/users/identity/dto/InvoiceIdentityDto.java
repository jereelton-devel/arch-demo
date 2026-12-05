package com.huntercodexs.cinegate.users.identity.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Buyer of the invoice (spec 016, R3): name and complete CPF, only for CINEGATE-ORDER when the customer asked for the
 * CPF on the invoice.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Invoice Identity")
public class InvoiceIdentityDto {

    @Schema(example = "Maria Souza")
    private String name;

    @Schema(description = "Complete CPF (11 digits)", example = "52998224725")
    private String document;

    /*no personal data in logs*/
    @Override
    public String toString() {
        return "InvoiceIdentityDto(***)";
    }
}
