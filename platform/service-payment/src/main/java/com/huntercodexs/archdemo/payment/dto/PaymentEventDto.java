package com.huntercodexs.archdemo.payment.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Settlement of a PIX sent to SERVICE-ORDER (POST .../service-order/api/internal/orders/{orderId}/payment-events).
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
public class PaymentEventDto {
    private Long paymentId;
    private Long orderId;
    /*APPROVED, REFUSED or EXPIRED*/
    private String status;
    private String transactionId;
    private String refusalReason;
    private LocalDateTime settledAt;
}
