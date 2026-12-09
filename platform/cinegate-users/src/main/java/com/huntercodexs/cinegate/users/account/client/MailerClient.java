package com.huntercodexs.cinegate.users.account.client;

import com.huntercodexs.cinegate.users.config.router.RouterClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;

/*CINEGATE-MAILER (internal service account). A failure never undoes the operation: the caller decides (resend)*/
@Slf4j
@Component
public class MailerClient {

    static final String MESSAGES_PATH = "/huntercodexs/api/v1/cinegate/messages";
    static final String PENDING_EMAIL = "PENDING_EMAIL";

    private final RouterClient routerClient;

    @Autowired
    public MailerClient(RouterClient routerClient) {
        this.routerClient = routerClient;
    }

    /*E-mail of the account (resolved by the MAILER in this service)*/
    public boolean send(String userId, String subject, String body) {
        return send(userId, subject, body, null);
    }

    /**
     * Spec 017: {@code PENDING_EMAIL} sends to the new e-mail waiting for the confirmation, also resolved by the
     * MAILER in this service (never an address given by the caller).
     */
    public boolean sendToPendingEmail(String userId, String subject, String body) {
        return send(userId, subject, body, PENDING_EMAIL);
    }

    private boolean send(String userId, String subject, String body, String recipient) {
        Map<String, Object> request = new HashMap<>();
        request.put("userId", userId);
        request.put("subject", subject);
        request.put("body", body);
        if (recipient != null) {
            request.put("recipient", recipient);
        }
        try {
            routerClient.exchangeInternal(HttpMethod.POST, MESSAGES_PATH, request, String.class);
            return true;
        } catch (RestClientException e) {
            log.warn("CINEGATE-MAILER request failed (email \"" + subject + "\" of user " + userId + " not sent): "
                    + e.getMessage());
            return false;
        }
    }
}
