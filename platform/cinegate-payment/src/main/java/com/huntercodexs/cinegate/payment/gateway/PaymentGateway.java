package com.huntercodexs.cinegate.payment.gateway;

import com.huntercodexs.cinegate.payment.domain.Charge;
import com.huntercodexs.cinegate.payment.domain.GatewayResult;

/**
 * External acquirer. The platform uses a simulated one; a real acquirer is a new implementation of this interface.
 */
public interface PaymentGateway {

    /** Card charge: answered at once (APPROVED or REFUSED). */
    GatewayResult charge(Charge charge);

    /** PIX charge: PENDING with the QR code; the acquirer settles it later (webhook / settlement). */
    GatewayResult createPix(Charge charge);

    /**
     * Refunds an approved transaction and returns the refund id.
     *
     * @throws IllegalStateException when the acquirer does not refund it
     */
    String refund(String transactionId);
}
