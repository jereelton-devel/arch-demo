package com.huntercodexs.archdemo.order.client;

import com.huntercodexs.archdemo.order.config.router.RouterClient;
import com.huntercodexs.archdemo.order.domain.UserId;
import com.huntercodexs.archdemo.order.dto.sales.MailerCallRequestDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Sends an email to a user through SERVICE-MAILER (via ROUTER). Returns false instead of failing: the e-mail is a
 * notification, the paid order stays valid (the tickets are also in the order).
 */
@Slf4j
@Component
public class MailerClient {

    static final String MESSAGES_PATH = "/huntercodexs/arch-demo/service-mailer/api/messages";

    @Autowired
    RouterClient routerClient;

    public boolean send(UserId userId, String subject, String body) {
        try {
            routerClient.exchange(HttpMethod.POST, MESSAGES_PATH, new MailerCallRequestDto(userId.value(), subject, body),
                    String.class);
            return true;
        } catch (RestClientException e) {
            log.warn("SERVICE-MAILER request failed (tickets not e-mailed): " + e.getMessage());
            return false;
        }
    }
}
