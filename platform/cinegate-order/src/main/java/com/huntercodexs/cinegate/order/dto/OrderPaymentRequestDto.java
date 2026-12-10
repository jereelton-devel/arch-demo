package com.huntercodexs.cinegate.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Order Payment Request", description = "Spec 026: the charge is asked to the partner; the customer "
        + "pays in the partner environment (card checkout or PIX). No card data goes through the platform")
public class OrderPaymentRequestDto {

    @Schema(example = "PIX", allowableValues = {"PIX", "CREDIT_CARD", "DEBIT_CARD"}, required = true)
    @NotBlank
    @Pattern(regexp = "PIX|CREDIT_CARD|DEBIT_CARD")
    private String method;

    @Schema(description = "Spec 033: required (true) when the showtime has already started and the late entry was "
            + "not accepted at the reservation")
    private Boolean lateEntryAccepted;
}
