package com.huntercodexs.archdemo.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

@Getter
@Setter
@ToString(exclude = "cardToken")
@NoArgsConstructor
@Schema(name = "Order Payment Request")
public class OrderPaymentRequestDto {

    @Schema(example = "CREDIT_CARD", allowableValues = {"PIX", "CREDIT_CARD"}, required = true)
    @NotBlank
    @Pattern(regexp = "PIX|CREDIT_CARD")
    private String method;

    @Schema(description = "Card token from the acquirer (CREDIT_CARD only). Simulated acquirer: tok_declined and "
            + "tok_insufficient_funds are refused, any other token is approved", example = "tok_visa")
    @Pattern(regexp = "tok_[a-z0-9_]{3,40}")
    private String cardToken;
}
