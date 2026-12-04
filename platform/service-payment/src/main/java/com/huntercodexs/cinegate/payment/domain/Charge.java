package com.huntercodexs.cinegate.payment.domain;

import com.huntercodexs.cinegate.payment.config.error.ApiError;
import com.huntercodexs.cinegate.payment.config.error.ApiException;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * What is sent to the acquirer. The card token is mandatory only for the methods that need it.
 */
@Getter
public final class Charge {

    private final OrderId orderId;
    private final Money amount;
    private final PaymentMethod method;
    private final CardToken cardToken;
    /*PIX only: until when the QR code can be paid (UTC); null = acquirer default*/
    private final LocalDateTime expiresAt;

    public Charge(OrderId orderId, Money amount, PaymentMethod method, CardToken cardToken) {
        this(orderId, amount, method, cardToken, null);
    }

    public Charge(OrderId orderId, Money amount, PaymentMethod method, CardToken cardToken, LocalDateTime expiresAt) {
        if (orderId == null || amount == null || method == null) {
            throw new IllegalArgumentException("orderId, amount and method are required");
        }
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
        if (method.requiresCardToken() && cardToken == null) {
            throw new ApiException(ApiError.CARD_TOKEN_REQUIRED);
        }
        this.orderId = orderId;
        this.amount = amount;
        this.method = method;
        this.cardToken = method.requiresCardToken() ? cardToken : null;
        this.expiresAt = method == PaymentMethod.PIX ? expiresAt : null;
    }
}
