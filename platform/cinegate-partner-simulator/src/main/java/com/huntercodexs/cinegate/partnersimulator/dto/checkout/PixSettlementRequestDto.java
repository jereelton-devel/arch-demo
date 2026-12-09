package com.huntercodexs.cinegate.partnersimulator.dto.checkout;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Notice of the bank of the payer (BANK-SIMULATOR, spec 042): the PIX of a charge was paid. No data of the payer
 * besides the bank (spec 042, D4).
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "PIX Settlement")
public class PixSettlementRequestDto {

    @Schema(description = "End-to-end id of the transfer, unique per payment", example = "E9999999920261209221000abcdefghijk",
            required = true)
    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9]{1,64}")
    private String endToEndId;

    @Schema(description = "PIX \"copia e cola\" paid", example = "PIX-PARTNER-SIM|<chargeId>|50.00", required = true)
    @NotBlank
    private String pixCode;

    @Schema(example = "50.00", required = true)
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal amount;

    @Schema(description = "When the bank settled the transfer (UTC)", example = "2026-12-09T22:10:00")
    private LocalDateTime paidAt;

    @Schema(example = "Banco Demo", required = true)
    @NotBlank
    private String payerBank;
}
