package com.huntercodexs.archdemo.invoice.issuer;

import com.huntercodexs.archdemo.invoice.domain.*;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.Assert.*;

public class SimulatedInvoiceIssuerTest {

    @Test
    public void numberCarriesTheYearAndIsUnique() {
        SimulatedInvoiceIssuer issuer = new SimulatedInvoiceIssuer(
                Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC));
        InvoiceDraft draft = new InvoiceDraft(OrderId.of(1L), PartnerId.of(1L), Money.of("32"), null);
        IssuedInvoice first = issuer.issue(draft);
        IssuedInvoice second = issuer.issue(draft);
        assertTrue(first.getNumber().value().matches("SIM-2026-[0-9A-F]{8}"));
        assertNotEquals(first.getNumber(), second.getNumber());
        assertEquals(12, first.getVerificationCode().length());
    }
}
