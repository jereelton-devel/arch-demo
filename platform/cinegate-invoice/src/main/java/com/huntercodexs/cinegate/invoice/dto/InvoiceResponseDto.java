package com.huntercodexs.cinegate.invoice.dto;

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
@Schema(name = "Invoice Response")
public class InvoiceResponseDto {
    @Schema(description = "Public id (UUID, spec 025)")
    private String id;
    private String orderId;
    private String partnerId;
    @Schema(example = "64.00")
    private BigDecimal amount;
    private String description;
    @Schema(example = "SIM-2026-7F3A9C21")
    private String number;
    private String verificationCode;
    private LocalDateTime issuedAt;
    @Schema(description = "Present only when the customer asked for the CPF on the invoice (masked CPF, except in "
            + "the internal route of the issuing partner)")
    private BuyerDto buyer;
}
