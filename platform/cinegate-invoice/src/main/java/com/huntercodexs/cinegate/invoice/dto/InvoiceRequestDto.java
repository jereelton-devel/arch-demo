package com.huntercodexs.cinegate.invoice.dto;

import com.huntercodexs.cinegate.invoice.domain.PublicId;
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

    @Schema(description = "Order (CINEGATE-ORDER), public id (UUID)", example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34", required = true)
    @NotNull
    @Pattern(regexp = PublicId.PATTERN)
    private String orderId;

    @Schema(description = "Partner on whose behalf the invoice is issued, public id (UUID)", example = "3f2b8c1e-5d4a-4b6f-9e21-7c0d8a9b1f34",
            required = true)
    @NotNull
    @Pattern(regexp = PublicId.PATTERN)
    private String partnerId;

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
