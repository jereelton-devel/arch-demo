package com.huntercodexs.cinegate.partnersimulator.domain;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Pattern;

/**
 * Card typed by the customer in the simulated partner checkout (spec 034). Only validated and turned into a payment
 * outcome by the test cards: it is never stored nor logged (no toString with the data), like the card data a real
 * partner receives directly from the customer (spec 026).
 */
public final class CardPayment {

    /** Outcome of a test card. */
    public enum Outcome {
        APPROVED(true, true),
        APPROVED_WITHOUT_INVOICE(true, false),
        REFUSED(false, false);

        private final boolean approved;
        private final boolean issueInvoice;

        Outcome(boolean approved, boolean issueInvoice) {
            this.approved = approved;
            this.issueInvoice = issueInvoice;
        }

        public boolean approved() {
            return approved;
        }

        public boolean issueInvoice() {
            return issueInvoice;
        }
    }

    public static final String REFUSED_CARD = "4000000000000002";
    public static final String NO_INVOICE_CARD = "4000000000000010";

    private static final Pattern DIGITS = Pattern.compile("\\d{13,19}");
    private static final Pattern EXPIRY = Pattern.compile("(0[1-9]|1[0-2])/(\\d{2})");
    private static final Pattern CVV = Pattern.compile("\\d{3,4}");

    private final Outcome outcome;

    private CardPayment(Outcome outcome) {
        this.outcome = outcome;
    }

    /**
     * Validates the card (holder, Luhn number, expiry MM/YY not in the past, CVV with 3 or 4 digits); the error names
     * the invalid field, never its value.
     */
    public static CardPayment of(String holder, String number, String expiry, String cvv, LocalDate today) {
        if (holder == null || holder.trim().length() < 2) {
            throw invalid("holder");
        }
        String digits = number == null ? "" : number.replaceAll("[\\s-]", "");
        if (!DIGITS.matcher(digits).matches() || !luhn(digits)) {
            throw invalid("number");
        }
        if (expiry == null || !EXPIRY.matcher(expiry.trim()).matches()) {
            throw invalid("expiry");
        }
        String[] parts = expiry.trim().split("/");
        YearMonth validUntil = YearMonth.of(2000 + Integer.parseInt(parts[1]), Integer.parseInt(parts[0]));
        if (validUntil.isBefore(YearMonth.from(today))) {
            throw invalid("expiry");
        }
        if (cvv == null || !CVV.matcher(cvv.trim()).matches()) {
            throw invalid("cvv");
        }
        return new CardPayment(outcomeOf(digits));
    }

    public Outcome outcome() {
        return outcome;
    }

    static Outcome outcomeOf(String digits) {
        if (REFUSED_CARD.equals(digits)) {
            return Outcome.REFUSED;
        }
        if (NO_INVOICE_CARD.equals(digits)) {
            return Outcome.APPROVED_WITHOUT_INVOICE;
        }
        return Outcome.APPROVED;
    }

    static boolean luhn(String digits) {
        int sum = 0;
        boolean twice = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = digits.charAt(i) - '0';
            if (twice) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            twice = !twice;
        }
        return sum % 10 == 0;
    }

    private static ApiException invalid(String field) {
        return new ApiException(ApiError.INVALID_CARD, ApiError.INVALID_CARD.getMessage() + " [" + field + "]");
    }

    @Override
    public String toString() {
        return "CardPayment[" + outcome + "]";
    }
}
