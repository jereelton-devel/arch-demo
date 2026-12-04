package com.huntercodexs.archdemo.invoice.domain;

import lombok.Getter;

/**
 * Invoice of the tickets of an order, issued on behalf of the partner (the cinema sells the tickets; the
 * platform intermediates the sale).
 */
@Getter
public final class InvoiceDraft {

    private final OrderId orderId;
    private final PartnerId partnerId;
    private final Money amount;
    private final String description;

    public InvoiceDraft(OrderId orderId, PartnerId partnerId, Money amount, String description) {
        if (orderId == null || partnerId == null || amount == null) {
            throw new IllegalArgumentException("orderId, partnerId and amount are required");
        }
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
        this.orderId = orderId;
        this.partnerId = partnerId;
        this.amount = amount;
        this.description = description == null || description.trim().isEmpty()
                ? "Ingressos de cinema - pedido " + orderId
                : description.trim();
    }
}
