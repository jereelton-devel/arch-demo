package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** The new virtual card, with number and CVV: answered only once (the bank keeps only their hashes). */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Issued Card")
public class IssuedCardDto {
    @Schema(example = "5067991234567890")
    private String number;
    @Schema(example = "12/31")
    private String expiry;
    @Schema(example = "123")
    private String cvv;
    private String holderName;
    private String last4;
    private String status;

    @Override
    public String toString() {
        return "IssuedCardDto(last4=" + last4 + ")";
    }
}
