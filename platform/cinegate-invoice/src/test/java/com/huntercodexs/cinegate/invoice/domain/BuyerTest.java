package com.huntercodexs.cinegate.invoice.domain;

import org.junit.Test;

import static org.junit.Assert.*;

public class BuyerTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    @Test
    public void buyerWithValidCpf() {
        Buyer buyer = Buyer.of("  Maria Souza ", Cpf.of("529.982.247-25"));
        assertEquals("Maria Souza", buyer.name());
        assertEquals("52998224725", buyer.document().value());
        assertEquals("***.982.247-**", buyer.document().masked());
        assertFalse(buyer.toString().contains("52998224725"));
        assertEquals("Buyer(***.982.247-**)", buyer.toString());
    }

    @Test
    public void cpfRules() {
        assertTrue(Cpf.isValid("52998224725"));
        for (String invalid : new String[]{null, "", "5299822472", "52998224726", "11111111111", "529.982.24725",
                "529-982-247-25", "abc"}) {
            assertFalse(String.valueOf(invalid), Cpf.isValid(invalid));
        }
    }

    @Test
    public void nameAndDocumentAreRequired() {
        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 121; i++) {
            longName.append('x');
        }
        for (String name : new String[]{null, " ", longName.toString()}) {
            try {
                Buyer.of(name, Cpf.of("52998224725"));
                fail(name);
            } catch (IllegalArgumentException expected) {
                assertEquals("buyer name must have 1-120 characters", expected.getMessage());
            }
        }
        try {
            Buyer.of("Maria", null);
            fail();
        } catch (IllegalArgumentException expected) {
            assertEquals("buyer document is required", expected.getMessage());
        }
    }

    @Test
    public void draftWithoutBuyerIsTheCurrentInvoice() {
        InvoiceDraft draft = new InvoiceDraft(OrderId.of(uuid(1)), PartnerId.of(uuid(1)), Money.of("10"), null);
        assertFalse(draft.hasBuyer());
        assertNull(draft.getBuyer());
        InvoiceDraft withBuyer = new InvoiceDraft(OrderId.of(uuid(1)), PartnerId.of(uuid(1)), Money.of("10"), null,
                Buyer.of("Maria", Cpf.of("52998224725")));
        assertTrue(withBuyer.hasBuyer());
    }
}
