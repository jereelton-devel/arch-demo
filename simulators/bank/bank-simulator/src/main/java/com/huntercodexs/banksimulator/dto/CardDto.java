package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Debit card of the account, masked (spec 043). */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Card")
public class CardDto {
    @Schema(example = "1234")
    private String last4;
    @Schema(example = "12/31")
    private String expiry;
    @Schema(allowableValues = {"ACTIVE", "BLOCKED"})
    private String status;
    private String holderName;
}
