package com.huntercodexs.cinegate.partnersimulator.dto.checkout;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * What the customer sees in the partner checkout (spec 034): the charge and what is being bought. No reservation code
 * and no transaction data: the page is open to whoever has the charge link.
 */
@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "Checkout Charge")
public class CheckoutChargeDto {

    private String chargeId;
    private String partnerName;

    @Schema(allowableValues = {"PIX", "CREDIT_CARD"})
    private String method;

    @Schema(allowableValues = {"PENDING", "PAID", "REFUSED", "EXPIRED", "REFUNDED"})
    private String status;

    private BigDecimal amount;
    private LocalDateTime expiresAt;
    private LocalDateTime paidAt;
    private String invoiceNumber;
    private String movieTitle;
    private String room;
    private LocalDateTime startsAt;
    private List<String> seats;
}
