package com.huntercodexs.banksimulator.card;

import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.pix.NoticeSigner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Accredited merchants (bank.card.merchants = "id:name:secret,...") and the check of their signed requests: X-Merchant-Id,
 * X-Timestamp (epoch seconds) and X-Signature = "sha256=" + HMAC-SHA256(secret, timestamp + "." + raw body), the
 * scheme of the PIX notice (spec 042). Unknown merchant, bad signature or old timestamp -> 14027.
 */
@Component
public class MerchantDirectory {

    private final Map<String, Merchant> merchants;
    private final long toleranceSeconds;
    private final Clock clock;

    public MerchantDirectory(@Value("${bank.card.merchants:}") String merchants,
                             @Value("${bank.card.signature-tolerance-seconds:300}") long toleranceSeconds,
                             Clock clock) {
        this.merchants = parse(merchants);
        this.toleranceSeconds = toleranceSeconds;
        this.clock = clock;
    }

    static Map<String, Merchant> parse(String merchants) {
        Map<String, Merchant> parsed = new LinkedHashMap<>();
        if (merchants == null) {
            return parsed;
        }
        for (String item : merchants.split(",")) {
            String[] parts = item.trim().split(":", 3);
            if (parts.length == 3 && !parts[0].trim().isEmpty() && !parts[2].trim().isEmpty()) {
                parsed.put(parts[0].trim(), new Merchant(parts[0].trim(), parts[1].trim(), parts[2].trim()));
            }
        }
        return parsed;
    }

    /** The merchant of a signed request, or 14027. */
    public Merchant verify(String merchantId, String timestamp, String signature, byte[] body) {
        Merchant merchant = merchantId == null ? null : merchants.get(merchantId.trim());
        if (merchant == null || timestamp == null || signature == null || !withinWindow(timestamp)) {
            throw new ApiException(ApiError.INVALID_MERCHANT);
        }
        String expected = NoticeSigner.sign(merchant.getSecret(), timestamp.trim(), body);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(ApiError.INVALID_MERCHANT);
        }
        return merchant;
    }

    private boolean withinWindow(String timestamp) {
        try {
            long sent = Long.parseLong(timestamp.trim());
            return Math.abs(clock.instant().getEpochSecond() - sent) <= toleranceSeconds;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
