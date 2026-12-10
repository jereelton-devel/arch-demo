package com.huntercodexs.cinegate.partnerintegration.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

/**
 * Charge data of a CHARGE_* / INVOICE_* event (specs 026 and 018). No personal data of the payer.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Partner Event Charge")
public class PartnerEventChargeDto {

    @Schema(description = "Charge id in the partner system", required = true)
    private String chargeId;

    @Schema(allowableValues = {"PIX", "CREDIT_CARD", "DEBIT_CARD"}, description = "Required by CHARGE_PAID")
    private String method;

    @Schema(example = "50.00", description = "Required by CHARGE_PAID")
    private BigDecimal amount;

    @Schema(description = "Transaction id of the partner (proof of payment); required by CHARGE_PAID")
    private String transactionId;

    @Schema(description = "ISO-8601 UTC; required by CHARGE_PAID", example = "2026-12-06T12:00:00Z")
    private String paidAt;

    @Schema(description = "Invoice issued by the partner; required by INVOICE_ISSUED and INVOICE_CANCELED, optional in CHARGE_PAID")
    private String invoiceNumber;
}
