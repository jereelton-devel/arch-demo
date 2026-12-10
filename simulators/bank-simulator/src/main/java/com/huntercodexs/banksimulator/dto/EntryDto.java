package com.huntercodexs.banksimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Line of the statement. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "Statement Entry")
public class EntryDto {
    private String id;
    @Schema(allowableValues = {"PIX_OUT", "PIX_RETURN", "DEPOSIT", "CARD_DEBIT", "CARD_REFUND"})
    private String kind;
    private BigDecimal amount;
    @Schema(description = "Receiver of the PIX (null for a deposit)")
    private String counterparty;
    private String description;
    @Schema(allowableValues = {"PENDING_NOTICE", "SETTLED", "RETURNED"})
    private String status;
    private String returnReason;
    private String endToEndId;
    @Schema(description = "UTC")
    private LocalDateTime createdAt;
}
