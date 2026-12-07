package com.huntercodexs.cinegate.partnersimulator.domain;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.*;

/** Test cards and validation of the card typed in the partner checkout (spec 034). */
public class CardPaymentTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    private static CardPayment card(String number, String expiry, String cvv) {
        return CardPayment.of("MARIA SILVA", number, expiry, cvv, TODAY);
    }

    @Test
    public void testCardsDecideTheOutcome() {
        assertEquals(CardPayment.Outcome.APPROVED, card("4111 1111 1111 1111", "12/30", "123").outcome());
        assertEquals(CardPayment.Outcome.REFUSED, card("4000 0000 0000 0002", "12/30", "123").outcome());
        assertEquals(CardPayment.Outcome.APPROVED_WITHOUT_INVOICE, card("4000-0000-0000-0010", "12/30", "123").outcome());
        /*any other valid number is approved*/
        assertEquals(CardPayment.Outcome.APPROVED, card("5555555555554444", "12/26", "1234").outcome());
        assertTrue(CardPayment.Outcome.APPROVED.issueInvoice());
        assertFalse(CardPayment.Outcome.APPROVED_WITHOUT_INVOICE.issueInvoice());
        assertFalse(CardPayment.Outcome.REFUSED.approved());
    }

    @Test
    public void luhn() {
        assertTrue(CardPayment.luhn("4111111111111111"));
        assertTrue(CardPayment.luhn("4000000000000002"));
        assertTrue(CardPayment.luhn("4000000000000010"));
        assertFalse(CardPayment.luhn("4111111111111112"));
    }

    @Test
    public void invalidFieldsAreNamedWithoutTheirValues() {
        assertInvalid("number", () -> card("4111111111111112", "12/30", "123"));
        assertInvalid("number", () -> card("4111", "12/30", "123"));
        assertInvalid("number", () -> card(null, "12/30", "123"));
        assertInvalid("expiry", () -> card("4111111111111111", "11/26", "123"));
        assertInvalid("expiry", () -> card("4111111111111111", "13/30", "123"));
        assertInvalid("expiry", () -> card("4111111111111111", "1230", "123"));
        assertInvalid("cvv", () -> card("4111111111111111", "12/30", "12a"));
        assertInvalid("holder", () -> CardPayment.of(" ", "4111111111111111", "12/30", "123", TODAY));
    }

    @Test
    public void toStringHasNoCardData() {
        assertEquals("CardPayment[APPROVED]", card("4111111111111111", "12/30", "123").toString());
    }

    private static void assertInvalid(String field, Runnable action) {
        try {
            action.run();
            fail("expected 9019 for " + field);
        } catch (ApiException e) {
            assertEquals(9019, e.getErrorCode());
            assertEquals("Invalid card data [" + field + "]", e.getMessage());
            assertFalse(e.getMessage().contains("4111"));
        }
    }
}
