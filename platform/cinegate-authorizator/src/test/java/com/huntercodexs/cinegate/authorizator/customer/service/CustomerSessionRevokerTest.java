package com.huntercodexs.cinegate.authorizator.customer.service;

import org.junit.Test;
import org.springframework.security.oauth2.common.DefaultOAuth2AccessToken;
import org.springframework.security.oauth2.common.DefaultOAuth2RefreshToken;
import org.springframework.security.oauth2.common.OAuth2AccessToken;
import org.springframework.security.oauth2.provider.token.TokenStore;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.*;

/*Spec 017: every access and refresh token of the customer, of every customer app client, is removed*/
public class CustomerSessionRevokerTest {

    @Test
    public void removesTheAccessAndRefreshTokensOfEveryCustomerClient() {
        TokenStore store = mock(TokenStore.class);
        DefaultOAuth2AccessToken phone = new DefaultOAuth2AccessToken("a-1");
        phone.setRefreshToken(new DefaultOAuth2RefreshToken("r-1"));
        DefaultOAuth2AccessToken browser = new DefaultOAuth2AccessToken("a-2");
        when(store.findTokensByClientIdAndUserName("cinegate_customer_app", "customer:u1"))
                .thenReturn(Arrays.<OAuth2AccessToken>asList(phone, browser));
        when(store.findTokensByClientIdAndUserName("other_app", "customer:u1"))
                .thenReturn(Collections.<OAuth2AccessToken>emptyList());

        int revoked = new CustomerSessionRevoker(store, " cinegate_customer_app , other_app ,").revokeAll("customer:u1");

        assertEquals(2, revoked);
        verify(store).removeRefreshToken(phone.getRefreshToken());
        verify(store).removeAccessToken(phone);
        verify(store).removeAccessToken(browser);
        verify(store).findTokensByClientIdAndUserName("other_app", "customer:u1");
    }

    /*Bug found starting the service: the OAuth2 configuration creates the TokenStore and needs the customer login,
     *which needs this bean; without the lazy TokenStore the context fails (circular reference)*/
    @Test
    public void tokenStoreIsInjectedLazily() throws Exception {
        java.lang.reflect.Constructor<CustomerSessionRevoker> constructor =
                CustomerSessionRevoker.class.getConstructor(TokenStore.class, String.class);
        assertTrue(constructor.getParameters()[0].isAnnotationPresent(org.springframework.context.annotation.Lazy.class));
    }
}
