package com.huntercodexs.cinegate.order.dto.sales;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentCallResponseDto {
    private String id;
    private String status;
    private String refusalReason;
    private String pixQrCode;
    private LocalDateTime expiresAt;
}
