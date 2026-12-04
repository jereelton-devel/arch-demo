package com.huntercodexs.archdemo.invoice.domain;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class InvoiceDraftTest {

    @Test
    public void defaultDescriptionMentionsTheOrder() {
        InvoiceDraft draft = new InvoiceDraft(OrderId.of(5L), PartnerId.of(1L), Money.of("64"), " ");
        assertEquals("Ingressos de cinema - pedido 5", draft.getDescription());
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroAmountIsRejected() {
        new InvoiceDraft(OrderId.of(5L), PartnerId.of(1L), Money.of("0.00"), null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidInvoiceNumberIsRejected() {
        InvoiceNumber.of("sim 1");
    }
}
