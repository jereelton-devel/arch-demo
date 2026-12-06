package com.huntercodexs.cinegate.payment.dto;

import com.huntercodexs.cinegate.payment.domain.PublicId;
import com.huntercodexs.cinegate.payment.domain.CardToken;
import com.huntercodexs.cinegate.payment.domain.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@ToString(exclude = "cardToken")
@NoArgsConstructor
@Schema(name = "Payment Request")
public class PaymentRequestDto {

    @Schema(description = "Order (CINEGATE-ORDER), public id (UUID)", example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34",
            required = true)
    @NotNull
    @Pattern(regexp = PublicId.PATTERN)
    private String orderId;

    @Schema(description = "Amount (BRL)", example = "64.00", required = true)
    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal amount;

    @Schema(example = "CREDIT_CARD", allowableValues = {"PIX", "CREDIT_CARD"}, required = true)
    @NotBlank
    @Pattern(regexp = PaymentMethod.FORMAT)
    private String method;

    @Schema(description = "Card token from the acquirer (CREDIT_CARD only). Simulator: tok_declined and "
            + "tok_insufficient_funds are refused, any other token is approved", example = "tok_visa")
    @Pattern(regexp = CardToken.FORMAT)
    private String cardToken;

    @Schema(description = "PIX only: until when the QR code can be paid (UTC, in the future). Default: "
            + "payment.pix.default-expiration-minutes. CINEGATE-ORDER sends the end of the seat reservation",
            example = "2026-12-03T12:10:00")
    private LocalDateTime expiresAt;
}
