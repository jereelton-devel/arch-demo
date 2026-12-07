package com.huntercodexs.cinegate.order.dto.integration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class IntegrationChargeDto {
    private String chargeId;
    private String reservationCode;
    private String method;
    private BigDecimal amount;
    private String status;
    private String checkoutUrl;
    private String pixQrCode;
    private LocalDateTime expiresAt;
    private String transactionId;
    private LocalDateTime paidAt;
    private LocalDateTime refundedAt;
    private String invoiceNumber;
    private LocalDateTime invoiceCanceledAt;
}
