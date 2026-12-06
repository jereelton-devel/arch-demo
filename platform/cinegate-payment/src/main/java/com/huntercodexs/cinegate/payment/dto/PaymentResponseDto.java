package com.huntercodexs.cinegate.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Payment Response")
public class PaymentResponseDto {
    @Schema(description = "Public id (UUID, spec 025)")
    private String id;
    private String orderId;
    @Schema(example = "64.00")
    private BigDecimal amount;
    @Schema(example = "CREDIT_CARD")
    private String method;
    @Schema(example = "APPROVED", allowableValues = {"PENDING", "APPROVED", "REFUSED", "EXPIRED", "REFUNDED"})
    private String status;
    @Schema(description = "Acquirer transaction (APPROVED only)", example = "SIM-1A2B3C4D5E6F7A8B")
    private String transactionId;
    @Schema(description = "Acquirer reason (REFUSED only)")
    private String refusalReason;
    @Schema(description = "PIX only: payload to pay (copia e cola)")
    private String pixQrCode;

    @Schema(description = "PIX only: until when the QR code can be paid (UTC)")
    private LocalDateTime expiresAt;

    private LocalDateTime settledAt;

    @Schema(description = "Acquirer refund (REFUNDED only)")
    private String refundId;

    private LocalDateTime refundedAt;

    private LocalDateTime createdAt;
}
