package com.huntercodexs.archdemo.postalcode.service;

import com.huntercodexs.archdemo.postalcode.config.codexsresponser.exception.CodexsResponserException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;

import static com.huntercodexs.archdemo.postalcode.config.codexsresponser.settings.CodexsResponserSettings.codexsResponserExpectedErrors.SERVICE_ERROR_WEBHOOK_INVALID;

/**
 * Validates the webhook informed by the client before the service calls it (SSRF protection).
 * Only http/https URLs are accepted. With service.webhook.block-private-network=true, hosts that resolve to
 * loopback, private, link-local or multicast addresses are rejected too (keep it false only for local tests).
 */
@Slf4j
@Component
public class WebhookValidator {

    @Value("${service.webhook.block-private-network:true}")
    boolean blockPrivateNetwork;

    public void validate(String webhook) {
        URI uri;
        try {
            uri = new URI(webhook);
        } catch (URISyntaxException e) {
            throw new CodexsResponserException(SERVICE_ERROR_WEBHOOK_INVALID);
        }

        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new CodexsResponserException(SERVICE_ERROR_WEBHOOK_INVALID);
        }

        if (!blockPrivateNetwork) {
            return;
        }

        try {
            for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                if (address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()
                        || address.isAnyLocalAddress() || address.isMulticastAddress()) {
                    log.warn("Webhook rejected (private network): " + uri.getHost());
                    throw new CodexsResponserException(SERVICE_ERROR_WEBHOOK_INVALID);
                }
            }
        } catch (UnknownHostException e) {
            throw new CodexsResponserException(SERVICE_ERROR_WEBHOOK_INVALID);
        }
    }
}
