package com.huntercodexs.cinegate.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Payment", description = "Spec 026: proof of the payment made to the partner (told by the partner)")
public class PaymentDto {

    @Schema(allowableValues = {"PIX", "CREDIT_CARD", "DEBIT_CARD"})
    private String method;

    @Schema(description = "Transaction id of the partner (charger)")
    private String transactionId;

    private LocalDateTime paidAt;

    @Schema(example = "48.00")
    private BigDecimal amount;
}
