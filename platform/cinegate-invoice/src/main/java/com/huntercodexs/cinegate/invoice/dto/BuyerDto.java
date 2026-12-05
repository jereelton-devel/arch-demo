package com.huntercodexs.cinegate.invoice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/**
 * Buyer on the invoice (spec 016). Request: complete CPF (digits or formatted). Common responses: masked CPF;
 * complete only in the internal route used by the partner that issued the invoice.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Invoice Buyer")
public class BuyerDto {

    @Schema(example = "Maria Souza", required = true)
    @NotBlank
    @Size(max = 120)
    private String name;

    @Schema(description = "CPF; masked in the responses", example = "***.982.247-**", required = true)
    @NotBlank
    @Size(max = 14)
    private String document;

    /*no personal data in logs*/
    @Override
    public String toString() {
        return "BuyerDto(***)";
    }
}
