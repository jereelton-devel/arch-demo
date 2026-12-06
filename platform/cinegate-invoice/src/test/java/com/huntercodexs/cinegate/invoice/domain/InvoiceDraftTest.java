package com.huntercodexs.cinegate.invoice.domain;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class InvoiceDraftTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    @Test
    public void defaultDescriptionMentionsTheOrder() {
        InvoiceDraft draft = new InvoiceDraft(OrderId.of(uuid(5)), PartnerId.of(uuid(1)), Money.of("64"), " ");
        assertEquals("Ingressos de cinema - pedido " + uuid(5), draft.getDescription());
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroAmountIsRejected() {
        new InvoiceDraft(OrderId.of(uuid(5)), PartnerId.of(uuid(1)), Money.of("0.00"), null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidInvoiceNumberIsRejected() {
        InvoiceNumber.of("sim 1");
    }
}
