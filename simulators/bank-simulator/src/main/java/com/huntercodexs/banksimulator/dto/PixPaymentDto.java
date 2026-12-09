package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Receipt of a PIX. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PIX Payment")
public class PixPaymentDto {
    private String endToEndId;
    @Schema(allowableValues = {"SETTLED", "PENDING_NOTICE", "RETURNED"})
    private String status;
    private String receiverName;
    private BigDecimal amount;
    private String description;
    @Schema(description = "UTC")
    private LocalDateTime createdAt;
    @Schema(description = "Why the money came back (RETURNED)",
            allowableValues = {"CHARGE_EXPIRED", "CHARGE_NOT_PENDING", "AMOUNT_MISMATCH", "UNKNOWN_CODE",
                    "RECEIVER_UNAVAILABLE", "REJECTED"})
    private String returnReason;
}
