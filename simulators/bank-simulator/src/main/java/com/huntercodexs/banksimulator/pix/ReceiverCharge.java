package com.huntercodexs.banksimulator.pix;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** What the receiver tells about the charge of a PIX code before the payment. */
@Getter
@AllArgsConstructor
public class ReceiverCharge {
    private final String receiverName;
    private final BigDecimal amount;
    private final String status;
    private final LocalDateTime expiresAt;
    private final String description;

    public boolean isPayable(LocalDateTime now) {
        return "PENDING".equals(status) && (expiresAt == null || now.isBefore(expiresAt));
    }
}
