package com.huntercodexs.cinegate.partnersimulator.domain;

/**
 * How the customer pays the partner: card in the partner checkout or the partner PIX (spec 026); debit card authorized
 * by the bank of the customer in the same checkout (spec 043).
 */
public enum ChargeMethod {
    PIX, CREDIT_CARD, DEBIT_CARD;

    /** Paid in the card checkout page of the partner. */
    public boolean isCard() {
        return this == CREDIT_CARD || this == DEBIT_CARD;
    }
}
