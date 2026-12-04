package com.huntercodexs.archdemo.users.account.client;

import com.huntercodexs.archdemo.users.config.error.ApiError;
import com.huntercodexs.archdemo.users.config.error.ApiException;
import com.huntercodexs.archdemo.users.config.router.RouterClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;

/**
 * Customer login credential in SERVICE-AUTHORIZATOR (spec 015): internal routes, internal service account only.
 */
@Slf4j
@Component
public class CredentialClient {

    static final String CUSTOMERS_PATH = "/huntercodexs/arch-demo/service-authorizator/api/internal/customers";
    /*AUTHORIZATOR: user id or email already has a credential*/
    private static final int CREDENTIAL_ALREADY_EXISTS = 10001;

    private final RouterClient routerClient;

    @Autowired
    public CredentialClient(RouterClient routerClient) {
        this.routerClient = routerClient;
    }

    /** Creates the credential (pending verification). 2002 when the email already has one, 2008 on failures. */
    public void create(Long userId, String email, String password) {
        Map<String, Object> body = new HashMap<>();
        body.put("userId", userId);
        body.put("email", email);
        body.put("password", password);
        try {
            routerClient.exchangeInternal(HttpMethod.POST, CUSTOMERS_PATH, body, String.class);
        } catch (HttpStatusCodeException e) {
            Integer code = RemoteErrors.errorCode(e);
            if (code != null && code == CREDENTIAL_ALREADY_EXISTS) {
                throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
            }
            log.warn("SERVICE-AUTHORIZATOR failed creating the credential: " + e.getStatusCode() + " " + code);
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        } catch (RestClientException e) {
            log.warn("SERVICE-AUTHORIZATOR unreachable creating the credential: " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Allows the login (idempotent in the AUTHORIZATOR). 2008 on failures: the verification can be retried. */
    public void activate(Long userId) {
        try {
            routerClient.exchangeInternal(HttpMethod.POST, CUSTOMERS_PATH + "/{userId}/activate", null, String.class,
                    userId);
        } catch (RestClientException e) {
            log.warn("SERVICE-AUTHORIZATOR failed activating the credential of user " + userId + ": " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Compensation and user removal (best effort): a failure is only logged. */
    public void delete(Long userId) {
        try {
            routerClient.exchangeInternal(HttpMethod.DELETE, CUSTOMERS_PATH + "/{userId}", null, Void.class, userId);
        } catch (RestClientException e) {
            log.error("Credential of user " + userId + " not removed from the AUTHORIZATOR: " + e.getMessage());
        }
    }
}
