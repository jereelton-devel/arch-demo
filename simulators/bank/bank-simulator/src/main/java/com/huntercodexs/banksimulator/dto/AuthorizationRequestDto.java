package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/** Debit card purchase asked by a merchant (spec 043). The card data is never logged (no toString with it). */
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Card Authorization Request")
public class AuthorizationRequestDto {

    @Schema(description = "Reference of the merchant (the charge); one authorization per reference", required = true)
    @NotBlank
    @Size(max = 64)
    private String merchantReference;

    @Schema(example = "5067991234567890", required = true)
    @NotBlank
    @Pattern(regexp = "[0-9 \\-]{13,23}")
    private String number;

    @Schema(example = "12/31", required = true)
    @NotBlank
    @Pattern(regexp = "(0[1-9]|1[0-2])/\\d{2}")
    private String expiry;

    @Schema(example = "123", required = true)
    @NotBlank
    @Pattern(regexp = "\\d{3,4}")
    private String cvv;

    @Schema(example = "MARIA SILVA")
    @Size(max = 80)
    private String holder;

    @Schema(example = "25.00", required = true)
    @NotNull
    private BigDecimal amount;

    @Schema(example = "Ingressos - O Ultimo Algoritmo")
    @Size(max = 160)
    private String description;

    @Override
    public String toString() {
        return "AuthorizationRequestDto(merchantReference=" + merchantReference + ", amount=" + amount + ")";
    }
}
