package com.huntercodexs.cinegate.router.config.filter;

import lombok.Getter;
import net.minidev.json.JSONObject;

import static com.huntercodexs.cinegate.router.config.setup.RouterMessagesSetup.SERVICE_TOKEN_OK;

/**
 * Outcome of the AUTHORIZATOR check_token call: the router status code and, for a valid token, the OAuth2 client
 * ("client_id") and the user ("user_name", absent on client_credentials tokens).
 */
@Getter
public final class CheckTokenResult {

    /*Principal of a customer token issued by the AUTHORIZATOR (spec 015)*/
    static final String CUSTOMER_PRINCIPAL_PREFIX = "customer:";

    private final int code;
    private final String clientId;
    private final String userName;

    private CheckTokenResult(int code, String clientId, String userName) {
        this.code = code;
        this.clientId = clientId;
        this.userName = userName;
    }

    static CheckTokenResult valid(String clientId, String userName) {
        return new CheckTokenResult(SERVICE_TOKEN_OK.getCode(), clientId, userName);
    }

    static CheckTokenResult valid(JSONObject body) {
        return valid(body.getAsString("client_id"), body.getAsString("user_name"));
    }

    static CheckTokenResult error(int code) {
        return new CheckTokenResult(code, null, null);
    }

    public boolean isValid() {
        return code == SERVICE_TOKEN_OK.getCode();
    }

    public boolean isCustomerToken() {
        return userName != null && userName.startsWith(CUSTOMER_PRINCIPAL_PREFIX);
    }

    /*Public id (UUID, spec 025) of the user in CINEGATE-USERS*/
    static final String CUSTOMER_ID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    /*The customer id of a "customer:{userId}" token; null for any other token (or a malformed id)*/
    public String customerId() {
        if (!isCustomerToken()) {
            return null;
        }
        String id = userName.substring(CUSTOMER_PRINCIPAL_PREFIX.length());
        return id.matches(CUSTOMER_ID_PATTERN) ? id : null;
    }
}
