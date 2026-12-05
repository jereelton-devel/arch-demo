package com.huntercodexs.cinegate.invoice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import javax.validation.Valid;
import javax.validation.constraints.*;
import java.math.BigDecimal;

@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Invoice Request")
public class InvoiceRequestDto {

    @Schema(description = "Order (CINEGATE-ORDER)", example = "1", required = true)
    @NotNull
    @Positive
    private Long orderId;

    @Schema(description = "Partner on whose behalf the invoice is issued", example = "1", required = true)
    @NotNull
    @Positive
    private Long partnerId;

    @Schema(description = "Amount (BRL)", example = "64.00", required = true)
    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal amount;

    @Schema(description = "Optional; default \"Ingressos de cinema - pedido {orderId}\"")
    @Size(max = 200)
    private String description;

    @Schema(description = "Optional (spec 016): only when the customer asked for the CPF on the invoice")
    @Valid
    private BuyerDto buyer;
}
