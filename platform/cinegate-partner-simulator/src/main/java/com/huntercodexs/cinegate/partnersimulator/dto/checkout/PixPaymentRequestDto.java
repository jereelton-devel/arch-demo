package com.huntercodexs.cinegate.partnersimulator.dto.checkout;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

/** The customer pays (or refuses) the PIX in the simulated bank app (spec 034). */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "PIX Payment")
public class PixPaymentRequestDto {

    @Schema(description = "PIX \"copia e cola\" of the charge", example = "PIX-PARTNER-SIM|<chargeId>|50.00",
            required = true)
    @NotBlank
    private String pixCode;

    @Schema(example = "APPROVED", allowableValues = {"APPROVED", "REFUSED"}, required = true)
    @NotBlank
    @Pattern(regexp = "APPROVED|REFUSED")
    private String outcome;
}
