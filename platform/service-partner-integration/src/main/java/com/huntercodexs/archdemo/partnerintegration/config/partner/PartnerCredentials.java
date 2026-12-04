package com.huntercodexs.archdemo.partnerintegration.config.partner;

import com.huntercodexs.archdemo.partnerintegration.config.error.ApiError;
import com.huntercodexs.archdemo.partnerintegration.config.error.ApiException;
import com.huntercodexs.archdemo.partnerintegration.database.model.PartnerEntity;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Credentials of the partners, by partner code: API key of the partner system (outgoing calls,
 * partner.api-keys[CINE-DEMO]) and secret of the partner webhooks (incoming events, partner.webhook-secrets[CINE-DEMO]).
 */
@Slf4j
@Getter
@Component
@ConfigurationProperties(prefix = "partner")
public class PartnerCredentials {

    private final Map<String, String> apiKeys = new HashMap<>();

    /*secrets of the partner webhooks (HMAC), by partner code: partner.webhook-secrets[CINE-DEMO]=...*/
    private final Map<String, String> webhookSecrets = new HashMap<>();

    /** Secret of the partner events; empty when not configured (the event is rejected). Never logged. */
    public Optional<String> webhookSecretOf(String partnerCode) {
        return webhookSecrets.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(partnerCode))
                .map(Map.Entry::getValue)
                .filter(secret -> secret != null && !secret.isEmpty())
                .findFirst();
    }

    public String apiKeyOf(PartnerEntity partner) {
        return apiKeys.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(partner.getCode()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElseThrow(() -> {
                    log.error("No API key configured for partner " + partner.getCode());
                    return new ApiException(ApiError.PARTNER_FAIL);
                });
    }
}
