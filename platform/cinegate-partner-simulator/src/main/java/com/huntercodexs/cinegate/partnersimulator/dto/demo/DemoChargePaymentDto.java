package com.huntercodexs.cinegate.partnersimulator.dto.demo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Demo Charge Payment", description = "The customer pays (or is refused) in the partner checkout/PIX")
public class DemoChargePaymentDto {

    @Schema(example = "APPROVED", allowableValues = {"APPROVED", "REFUSED"}, required = true)
    @NotBlank
    @Pattern(regexp = "APPROVED|REFUSED")
    private String outcome;

    @Schema(description = "Issue the invoice together with the payment (true); false = issue it later by "
            + "/demo/charges/{chargeId}/invoice", example = "true")
    private Boolean issueInvoice;

    @Schema(description = "Approve even after the hold time, also when the charge already expired (late payment: the "
            + "seats are not sold and the platform asks the refund) (false)", example = "false")
    private Boolean late;
}
