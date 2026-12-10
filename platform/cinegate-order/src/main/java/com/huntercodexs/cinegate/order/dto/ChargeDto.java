package com.huntercodexs.cinegate.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Charge", description = "Spec 026: where the customer pays the partner (PAYMENT_PENDING only)")
public class ChargeDto {

    @Schema(allowableValues = {"PIX", "CREDIT_CARD", "DEBIT_CARD"})
    private String method;

    @Schema(description = "Partner checkout (CREDIT_CARD, DEBIT_CARD)")
    private String checkoutUrl;

    @Schema(description = "Partner PIX payload, copia e cola (PIX)")
    private String pixQrCode;

    @Schema(description = "Until when the charge can be paid (UTC): the end of the reservation")
    private LocalDateTime expiresAt;
}
