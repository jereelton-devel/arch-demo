package com.huntercodexs.cinegate.partnersimulator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Charge asked by the platform (spec 026): only reservation code, amount, method and deadline, never personal data of the customer.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Charge Request")
public class ChargeRequestDto {

    @Schema(example = "50.00", required = true)
    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal amount;

    @Schema(example = "PIX", allowableValues = {"PIX", "CREDIT_CARD", "DEBIT_CARD"}, required = true)
    @NotBlank
    @Pattern(regexp = "PIX|CREDIT_CARD|DEBIT_CARD")
    private String method;

    @Schema(description = "Deadline asked by the platform (UTC); the charge never outlives the reservation")
    private LocalDateTime expiresAt;
}
