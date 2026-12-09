package com.huntercodexs.cinegate.authorizator.customer.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.oauth2.common.OAuth2AccessToken;
import org.springframework.security.oauth2.provider.token.TokenStore;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Ends every session of a customer (spec 017): access and refresh tokens of the principal "customer:{userId}" issued
 * to the customer app clients. Used when the password changes (reset or change).
 */
@Slf4j
@Component
public class CustomerSessionRevoker {

    private final TokenStore tokenStore;
    private final List<String> clientIds;

    /*@Lazy: the TokenStore is created by the OAuth2 configuration, which needs the customer login (and so this bean)*/
    public CustomerSessionRevoker(@Lazy TokenStore tokenStore,
                                  @Value("${auth.customer.client-ids:cinegate_customer_app}") String clientIds) {
        this.tokenStore = tokenStore;
        /*the @Value of Boot 2.0 does not split a list*/
        this.clientIds = Arrays.stream(clientIds.split(",")).map(String::trim).filter(id -> !id.isEmpty())
                .collect(Collectors.toList());
    }

    public int revokeAll(String principal) {
        int revoked = 0;
        for (String clientId : clientIds) {
            for (OAuth2AccessToken token : tokenStore.findTokensByClientIdAndUserName(clientId, principal)) {
                if (token.getRefreshToken() != null) {
                    tokenStore.removeRefreshToken(token.getRefreshToken());
                }
                tokenStore.removeAccessToken(token);
                revoked++;
            }
        }
        log.info("{} session(s) of {} revoked", revoked, principal);
        return revoked;
    }
}
