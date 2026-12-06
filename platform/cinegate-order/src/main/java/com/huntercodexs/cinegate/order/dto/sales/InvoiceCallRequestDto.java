package com.huntercodexs.cinegate.order.dto.sales;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvoiceCallRequestDto {
    private String orderId;
    private String partnerId;
    private BigDecimal amount;
    private String description;
    /*spec 016: only with "CPF na nota"; null = no personal data sent*/
    private InvoiceBuyerCallDto buyer;

    public InvoiceCallRequestDto(String orderId, String partnerId, BigDecimal amount, String description) {
        this(orderId, partnerId, amount, description, null);
    }
}
