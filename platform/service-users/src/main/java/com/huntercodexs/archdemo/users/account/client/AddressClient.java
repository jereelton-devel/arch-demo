package com.huntercodexs.archdemo.users.account.client;

import com.huntercodexs.archdemo.users.config.error.ApiError;
import com.huntercodexs.archdemo.users.config.error.ApiException;
import com.huntercodexs.archdemo.users.config.router.RouterClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;

/**
 * SERVICE-USER-ADDRESSES during the sign-up (spec 015), always with the internal service account: the app
 * Access-Code (APP-WEB) only reaches the account routes.
 */
@Slf4j
@Component
public class AddressClient {

    static final String ADDRESSES_PATH = "/huntercodexs/arch-demo/service-user-addresses/api/addresses";
    /*USER-ADDRESSES codes that mean "the address itself was refused": invalid data, postal code not found*/
    private static final int INVALID_DATA = 3000;
    private static final int POSTAL_CODE_NOT_FOUND = 3003;

    private final RouterClient routerClient;

    @Autowired
    public AddressClient(RouterClient routerClient) {
        this.routerClient = routerClient;
    }

    /** Creates the address of the user and returns its id. 2007 when the address is refused, 2008 on failures. */
    @SuppressWarnings("unchecked")
    public Long create(Long userId, String postalCode, String number, String complement) {
        Map<String, Object> body = new HashMap<>();
        body.put("userId", userId);
        body.put("postalCode", postalCode);
        body.put("number", number);
        body.put("complement", complement);
        try {
            ResponseEntity<Map> response = routerClient.exchangeInternal(HttpMethod.POST, ADDRESSES_PATH, body, Map.class);
            Object id = response.getBody() == null ? null : response.getBody().get("id");
            if (!(id instanceof Number)) {
                throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
            }
            return ((Number) id).longValue();
        } catch (HttpStatusCodeException e) {
            Integer code = RemoteErrors.errorCode(e);
            if (code != null && (code == INVALID_DATA || code == POSTAL_CODE_NOT_FOUND)) {
                throw new ApiException(ApiError.ADDRESS_REJECTED);
            }
            log.warn("SERVICE-USER-ADDRESSES failed on sign-up: " + e.getStatusCode() + " " + code);
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        } catch (RestClientException e) {
            log.warn("SERVICE-USER-ADDRESSES unreachable on sign-up: " + e.getMessage());
            throw new ApiException(ApiError.SIGN_UP_SERVICE_FAILURE);
        }
    }

    /** Compensation (best effort): a failure is only logged. */
    public void delete(Long addressId) {
        try {
            routerClient.exchangeInternal(HttpMethod.DELETE, ADDRESSES_PATH + "/{id}", null, Void.class, addressId);
        } catch (RestClientException e) {
            log.error("Sign-up compensation: address " + addressId + " not removed: " + e.getMessage());
        }
    }
}
