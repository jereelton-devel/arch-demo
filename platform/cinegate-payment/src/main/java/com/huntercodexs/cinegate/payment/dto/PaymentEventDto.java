package com.huntercodexs.cinegate.payment.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Settlement of a PIX sent to CINEGATE-ORDER (POST .../internal/orders/{orderId}/payment-events).
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
public class PaymentEventDto {
    /*public ids (spec 025)*/
    private String paymentId;
    private String orderId;
    /*APPROVED, REFUSED or EXPIRED*/
    private String status;
    private String transactionId;
    private String refusalReason;
    private LocalDateTime settledAt;
}
