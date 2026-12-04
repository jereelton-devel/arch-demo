package com.huntercodexs.archdemo.payment.gateway;

import com.huntercodexs.archdemo.payment.domain.CardToken;
import com.huntercodexs.archdemo.payment.domain.Charge;
import com.huntercodexs.archdemo.payment.domain.GatewayResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Simulated acquirer (SIMULADOR). Fixed and documented rules, like the test cards of a real acquirer sandbox:
 * <ul>
 *   <li>CREDIT_CARD with token {@code tok_declined}: refused (card declined);</li>
 *   <li>CREDIT_CARD with token {@code tok_insufficient_funds}: refused (insufficient funds);</li>
 *   <li>any other card token: approved;</li>
 *   <li>PIX: pending with a fake QR code, valid until the requested expiration (or
 *   {@code payment.pix.default-expiration-minutes}); settled by {@link SimulatedPixSettler} or by the demo endpoint
 *   {@code simulate-pix};</li>
 *   <li>refund: always accepted for its own transactions (prefix {@code SIM-}).</li>
 * </ul>
 */
@Slf4j
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    static final String PREFIX = "SIM-";
    private static final Map<CardToken, String> REFUSED_TOKENS = new HashMap<>();

    static {
        REFUSED_TOKENS.put(CardToken.of("tok_declined"), "card declined (simulated acquirer)");
        REFUSED_TOKENS.put(CardToken.of("tok_insufficient_funds"), "insufficient funds (simulated acquirer)");
    }

    @Autowired
    Clock clock;

    @Value("${payment.pix.default-expiration-minutes:10}")
    long defaultExpirationMinutes;

    @Override
    public GatewayResult charge(Charge charge) {
        String reason = charge.getCardToken() == null ? null : REFUSED_TOKENS.get(charge.getCardToken());
        if (reason != null) {
            log.info("Simulated acquirer refused order " + charge.getOrderId() + ": " + reason);
            return GatewayResult.refused(reason);
        }
        String transactionId = newId(PREFIX);
        log.info("Simulated acquirer approved order " + charge.getOrderId() + ": " + transactionId);
        return GatewayResult.approved(transactionId);
    }

    @Override
    public GatewayResult createPix(Charge charge) {
        String transactionId = newId(PREFIX + "PIX-");
        LocalDateTime expiresAt = charge.getExpiresAt() != null ? charge.getExpiresAt()
                : LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS).plusMinutes(defaultExpirationMinutes);
        /*fake "copia e cola" payload: identifies the transaction and the amount, not payable anywhere*/
        String qrCode = "00020101021226SIMULATED-PIX:" + transactionId + ":" + charge.getAmount().amount().toPlainString();
        log.info("Simulated acquirer created PIX for order " + charge.getOrderId() + ": " + transactionId
                + " (expires " + expiresAt + ")");
        return GatewayResult.pending(transactionId, qrCode, expiresAt);
    }

    @Override
    public String refund(String transactionId) {
        if (transactionId == null || !transactionId.startsWith(PREFIX)) {
            throw new IllegalStateException("unknown transaction for the simulated acquirer");
        }
        String refundId = newId(PREFIX + "RF-");
        log.info("Simulated acquirer refunded " + transactionId + ": " + refundId);
        return refundId;
    }

    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
