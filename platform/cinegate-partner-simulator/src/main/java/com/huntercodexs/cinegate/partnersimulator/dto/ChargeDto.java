package com.huntercodexs.cinegate.partnersimulator.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Charge")
public class ChargeDto {

    private String chargeId;
    private String reservationCode;

    @Schema(allowableValues = {"PIX", "CREDIT_CARD", "DEBIT_CARD"})
    private String method;

    private BigDecimal amount;

    @Schema(allowableValues = {"PENDING", "PAID", "REFUSED", "EXPIRED", "REFUNDED"})
    private String status;

    @Schema(description = "Partner checkout where the customer pays by card (CREDIT_CARD, DEBIT_CARD)")
    private String checkoutUrl;

    @Schema(description = "Partner PIX payload (copia e cola) (PIX)")
    private String pixQrCode;

    private LocalDateTime expiresAt;
    private String transactionId;
    private LocalDateTime paidAt;
    private LocalDateTime refundedAt;
    private String invoiceNumber;

    @Schema(description = "When the partner canceled the invoice (refunded charge, spec 018)")
    private LocalDateTime invoiceCanceledAt;
}
