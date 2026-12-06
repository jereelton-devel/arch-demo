package com.huntercodexs.cinegate.partnerintegration.invoice;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Invoice issued on behalf of the partner (spec 016, R6), as answered by CINEGATE-INVOICE.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(name = "Partner Invoice")
public class PartnerInvoiceDto {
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
    @Schema(description = "Only when the customer asked for the CPF on the invoice")
    private InvoiceBuyerDto buyer;

    @Override
    public String toString() {
        return "PartnerInvoiceDto(id=" + id + ", orderId=" + orderId + ", number=" + number + ")";
    }
}
