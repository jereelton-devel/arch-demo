package com.huntercodexs.cinegate.users.account.client;

import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.config.router.RouterClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;

/**
 * Customer login credential in CINEGATE-AUTHORIZATOR (spec 015): internal routes, internal service account only.
 */
@Slf4j
@Component
public class CredentialClient {

    static final String CUSTOMERS_PATH = "/huntercodexs/api/v1/cinegate/internal/customers";
    /*AUTHORIZATOR: user id or email already has a credential*/
    private static final int CREDENTIAL_ALREADY_EXISTS = 10001;
    /*AUTHORIZATOR (spec 017): password does not match / credential locked by failed attempts*/
    private static final int PASSWORD_MISMATCH = 10003;
    private static final int CREDENTIAL_LOCKED = 10004;

    private final RouterClient routerClient;

    @Autowired
    public CredentialClient(RouterClient routerClient) {
        this.routerClient = routerClient;
    }

    /** Creates the credential (pending verification). 2002 when the email already has one, 2008 on failures. */
    public void create(String userId, String email, String password) {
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
            log.warn("CINEGATE-AUTHORIZATOR failed creating the credential: " + e.getStatusCode() + " " + code);
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        } catch (RestClientException e) {
            log.warn("CINEGATE-AUTHORIZATOR unreachable creating the credential: " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Allows the login (idempotent in the AUTHORIZATOR). 2008 on failures: the verification can be retried. */
    public void activate(String userId) {
        try {
            routerClient.exchangeInternal(HttpMethod.POST, CUSTOMERS_PATH + "/{userId}/activate", null, String.class,
                    userId);
        } catch (RestClientException e) {
            log.warn("CINEGATE-AUTHORIZATOR failed activating the credential of user " + userId + ": " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Spec 017: new password; the AUTHORIZATOR ends every session of the customer. 2008 on failures. */
    public void changePassword(String userId, String password) {
        Map<String, Object> body = new HashMap<>();
        body.put("password", password);
        try {
            routerClient.exchangeInternal(HttpMethod.PUT, CUSTOMERS_PATH + "/{userId}/password", body, Void.class,
                    userId);
        } catch (RestClientException e) {
            log.warn("CINEGATE-AUTHORIZATOR failed changing the password of user " + userId + ": " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Spec 017: checks the current password. 2013 when it does not match, 2015 when locked, 2008 on failures. */
    public void checkPassword(String userId, String password) {
        Map<String, Object> body = new HashMap<>();
        body.put("password", password);
        try {
            routerClient.exchangeInternal(HttpMethod.POST, CUSTOMERS_PATH + "/{userId}/password/check", body,
                    Void.class, userId);
        } catch (HttpStatusCodeException e) {
            Integer code = RemoteErrors.errorCode(e);
            if (code != null && code == PASSWORD_MISMATCH) {
                throw new ApiException(ApiError.CURRENT_PASSWORD_MISMATCH);
            }
            if (code != null && code == CREDENTIAL_LOCKED) {
                throw new ApiException(ApiError.ACCOUNT_LOCKED);
            }
            log.warn("CINEGATE-AUTHORIZATOR failed checking the password: " + e.getStatusCode() + " " + code);
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        } catch (RestClientException e) {
            log.warn("CINEGATE-AUTHORIZATOR unreachable checking the password: " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Spec 017: new login e-mail (idempotent). 2002 when another credential has it, 2008 on failures. */
    public void changeEmail(String userId, String email) {
        Map<String, Object> body = new HashMap<>();
        body.put("email", email);
        try {
            routerClient.exchangeInternal(HttpMethod.PUT, CUSTOMERS_PATH + "/{userId}/email", body, String.class,
                    userId);
        } catch (HttpStatusCodeException e) {
            Integer code = RemoteErrors.errorCode(e);
            if (code != null && code == CREDENTIAL_ALREADY_EXISTS) {
                throw new ApiException(ApiError.EMAIL_ALREADY_EXISTS);
            }
            log.warn("CINEGATE-AUTHORIZATOR failed changing the login e-mail: " + e.getStatusCode() + " " + code);
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        } catch (RestClientException e) {
            log.warn("CINEGATE-AUTHORIZATOR unreachable changing the login e-mail: " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Compensation and user removal (best effort): a failure is only logged. */
    public void delete(String userId) {
        try {
            routerClient.exchangeInternal(HttpMethod.DELETE, CUSTOMERS_PATH + "/{userId}", null, Void.class, userId);
        } catch (RestClientException e) {
            log.error("Credential of user " + userId + " not removed from the AUTHORIZATOR: " + e.getMessage());
        }
    }
}
