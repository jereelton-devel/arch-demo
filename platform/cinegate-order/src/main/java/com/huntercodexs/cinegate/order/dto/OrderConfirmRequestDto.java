package com.huntercodexs.cinegate.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Optional body of POST /orders/{id}/confirm (spec 016). Without body (or without the field) the choice stays as it
 * is (false on the first confirmation): the confirmation works as before.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@Schema(name = "Order Confirm Request")
public class OrderConfirmRequestDto {

    @Schema(description = "\"CPF na nota\": name and CPF of the customer on the invoice issued on behalf of the "
            + "partner. Can be changed until the payment", example = "true")
    private Boolean documentOnInvoice;
}
