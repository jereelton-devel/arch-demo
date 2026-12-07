package com.huntercodexs.cinegate.partnersimulator.dto.checkout;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Card typed by the customer in the partner checkout (spec 034). Validated by CardPayment (9019) and discarded: no
 * toString, never stored nor logged.
 */
@Getter
@Setter
@NoArgsConstructor
@Schema(name = "Card Payment", description = "Test cards: 4111 1111 1111 1111 approved, 4000 0000 0000 0002 refused, "
        + "4000 0000 0000 0010 approved without invoice; any other valid number approved")
public class CardPaymentRequestDto {

    @Schema(example = "MARIA SILVA", required = true)
    private String holder;

    @Schema(example = "4111 1111 1111 1111", required = true)
    private String number;

    @Schema(example = "12/30", description = "MM/YY", required = true)
    private String expiry;

    @Schema(example = "123", required = true)
    private String cvv;

    @Override
    public String toString() {
        return "CardPaymentRequestDto[masked]";
    }
}
