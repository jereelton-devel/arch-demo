package com.huntercodexs.cinegate.order.dto.sales;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentCallRequestDto {
    private String orderId;
    private BigDecimal amount;
    private String method;
    private String cardToken;
    /*PIX only: the QR code cannot be paid after the seat reservation ends*/
    private LocalDateTime expiresAt;
}
