package com.huntercodexs.archdemo.users.account.client;

import com.huntercodexs.archdemo.users.config.router.RouterClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;

/*SERVICE-MAILER (internal service account). A failure never undoes the sign-up: the resend fixes it*/
@Slf4j
@Component
public class MailerClient {

    static final String MESSAGES_PATH = "/huntercodexs/arch-demo/service-mailer/api/messages";

    private final RouterClient routerClient;

    @Autowired
    public MailerClient(RouterClient routerClient) {
        this.routerClient = routerClient;
    }

    public boolean send(Long userId, String subject, String body) {
        Map<String, Object> request = new HashMap<>();
        request.put("userId", userId);
        request.put("subject", subject);
        request.put("body", body);
        try {
            routerClient.exchangeInternal(HttpMethod.POST, MESSAGES_PATH, request, String.class);
            return true;
        } catch (RestClientException e) {
            log.warn("SERVICE-MAILER request failed (verification email of user " + userId + " not sent): "
                    + e.getMessage());
            return false;
        }
    }
}
