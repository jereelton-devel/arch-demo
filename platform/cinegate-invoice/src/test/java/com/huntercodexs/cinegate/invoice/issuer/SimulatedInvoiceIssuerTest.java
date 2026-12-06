package com.huntercodexs.cinegate.invoice.issuer;

import com.huntercodexs.cinegate.invoice.domain.*;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.Assert.*;

public class SimulatedInvoiceIssuerTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    @Test
    public void numberCarriesTheYearAndIsUnique() {
        SimulatedInvoiceIssuer issuer = new SimulatedInvoiceIssuer(
                Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC));
        InvoiceDraft draft = new InvoiceDraft(OrderId.of(uuid(1)), PartnerId.of(uuid(1)), Money.of("32"), null);
        IssuedInvoice first = issuer.issue(draft);
        IssuedInvoice second = issuer.issue(draft);
        assertTrue(first.getNumber().value().matches("SIM-2026-[0-9A-F]{8}"));
        assertNotEquals(first.getNumber(), second.getNumber());
        assertEquals(12, first.getVerificationCode().length());
    }
}
