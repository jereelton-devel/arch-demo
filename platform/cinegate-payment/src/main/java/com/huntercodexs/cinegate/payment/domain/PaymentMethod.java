package com.huntercodexs.cinegate.payment.domain;

/**
 * PIX needs nothing else; CREDIT_CARD needs a card token (the card data never reaches the platform).
 */
public enum PaymentMethod {

    PIX(false), CREDIT_CARD(true);

    public static final String FORMAT = "PIX|CREDIT_CARD";

    private final boolean cardTokenRequired;

    PaymentMethod(boolean cardTokenRequired) {
        this.cardTokenRequired = cardTokenRequired;
    }

    public boolean requiresCardToken() {
        return cardTokenRequired;
    }
}
