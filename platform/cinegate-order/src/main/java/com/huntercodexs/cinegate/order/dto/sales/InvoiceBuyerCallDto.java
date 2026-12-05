package com.huntercodexs.cinegate.order.dto.sales;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Buyer of the invoice (spec 016): read from GET /internal/users/{id}/invoice-identity and sent as is to
 * CINEGATE-INVOICE. Not stored in the order; never logged.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvoiceBuyerCallDto {
    private String name;
    private String document;

    @Override
    public String toString() {
        return "InvoiceBuyerCallDto(***)";
    }
}
