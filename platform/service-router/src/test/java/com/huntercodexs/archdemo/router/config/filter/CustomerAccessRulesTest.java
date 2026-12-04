package com.huntercodexs.archdemo.router.config.filter;

import com.huntercodexs.archdemo.router.config.filter.model.AccessControlRouterEntity;
import org.junit.Test;

import static com.huntercodexs.archdemo.router.config.setup.RouterMessagesSetup.*;
import static org.junit.Assert.*;

/**
 * Spec 015: the token must belong to the client of the Access-Code (50014); customer Access-Codes forward the logged
 * customer (X-Customer-Id) and only accept anonymous tokens on their anonymous routes (50013).
 */
public class CustomerAccessRulesTest {

    static final String APP_BASIC = "YXJjaF9kZW1vX2N1c3RvbWVyX2FwcDoxMTExMTExMS0yMjIyLTMzMzMtNDQ0NC05OTk5OTk5OTk5OTk=";
    static final String OPERATOR_BASIC = "YXJjaF9kZW1vX2NsaWVudF8xOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTU1NTU1NTU1NTU1NQ==";
    static final String APP_CLIENT = "arch_demo_customer_app";
    static final String OPERATOR_CLIENT = "arch_demo_client_1";
    static final String USERS = "/huntercodexs/arch-demo/service-users/api";
    static final String ORDERS = "/huntercodexs/arch-demo/service-order/api/orders";

    static AccessControlRouterEntity appWeb() {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        entity.setAccessCode("APP-WEB");
        entity.setBasicAuth(APP_BASIC);
        entity.setCustomerAccess(true);
        entity.setAllowedRoutes(USERS + "/accounts/," + ORDERS);
        entity.setAnonymousRoutes(USERS + "/accounts/sign-up," + USERS + "/accounts/terms");
        return entity;
    }

    static AccessControlRouterEntity operatorCode() {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        entity.setAccessCode("XYZ-123");
        entity.setBasicAuth(OPERATOR_BASIC);
        return entity;
    }

    @Test
    public void customerTokenParsing() {
        assertEquals("42", CheckTokenResult.valid(APP_CLIENT, "customer:42").customerId());
        assertTrue(CheckTokenResult.valid(APP_CLIENT, "customer:42").isCustomerToken());
        assertNull(CheckTokenResult.valid(APP_CLIENT, null).customerId());
        assertNull(CheckTokenResult.valid(OPERATOR_CLIENT, "OAUTH2DEMO_USER").customerId());
        assertNull(CheckTokenResult.valid(APP_CLIENT, "customer:0").customerId());
        assertNull(CheckTokenResult.valid(APP_CLIENT, "customer:1 or 1=1").customerId());
        assertNull(CheckTokenResult.valid(APP_CLIENT, "customer:").customerId());
        assertFalse(CheckTokenResult.error(50002).isValid());
    }

    @Test
    public void tokenOfAnotherClientIsRejected() {
        assertEquals(SERVICE_TOKEN_CLIENT_MISMATCH_ERROR, AccessControlRouterFilter.accessError(
                appWeb(), CheckTokenResult.valid(OPERATOR_CLIENT, "OAUTH2DEMO_USER"), ORDERS));
        assertEquals(SERVICE_TOKEN_CLIENT_MISMATCH_ERROR, AccessControlRouterFilter.accessError(
                operatorCode(), CheckTokenResult.valid(APP_CLIENT, "customer:42"), ORDERS));
        assertEquals(SERVICE_TOKEN_CLIENT_MISMATCH_ERROR, AccessControlRouterFilter.accessError(
                operatorCode(), CheckTokenResult.valid(null, null), ORDERS));
        assertEquals(50014, SERVICE_TOKEN_CLIENT_MISMATCH_ERROR.getCode());
        assertEquals(401, SERVICE_TOKEN_CLIENT_MISMATCH_ERROR.getHttpStatus().value());
    }

    @Test
    public void customerTokenNeedsACustomerAccessCodeEvenWithTheSameClient() {
        AccessControlRouterEntity notCustomer = appWeb();
        notCustomer.setCustomerAccess(false);
        assertEquals(SERVICE_TOKEN_CLIENT_MISMATCH_ERROR, AccessControlRouterFilter.accessError(
                notCustomer, CheckTokenResult.valid(APP_CLIENT, "customer:42"), ORDERS));
    }

    @Test
    public void operatorFlowIsUnchanged() {
        CheckTokenResult operator = CheckTokenResult.valid(OPERATOR_CLIENT, "OAUTH2DEMO_USER");
        assertNull(AccessControlRouterFilter.accessError(operatorCode(), operator, ORDERS + "/1"));
        assertNull(AccessControlRouterFilter.customerIdFor(operatorCode(), operator));
    }

    @Test
    public void loggedCustomerReachesTheAllowedRoutes() {
        CheckTokenResult customer = CheckTokenResult.valid(APP_CLIENT, "customer:42");
        assertNull(AccessControlRouterFilter.accessError(appWeb(), customer, ORDERS));
        assertNull(AccessControlRouterFilter.accessError(appWeb(), customer, USERS + "/accounts/me"));
        assertEquals("42", AccessControlRouterFilter.customerIdFor(appWeb(), customer));
    }

    @Test
    public void anonymousTokenOnlyOnAnonymousRoutes() {
        CheckTokenResult anonymous = CheckTokenResult.valid(APP_CLIENT, null);
        assertNull(AccessControlRouterFilter.accessError(appWeb(), anonymous, USERS + "/accounts/sign-up"));
        assertNull(AccessControlRouterFilter.accessError(appWeb(), anonymous, USERS + "/accounts/terms"));
        assertEquals(SERVICE_CUSTOMER_LOGIN_REQUIRED_ERROR,
                AccessControlRouterFilter.accessError(appWeb(), anonymous, ORDERS));
        assertEquals(SERVICE_CUSTOMER_LOGIN_REQUIRED_ERROR,
                AccessControlRouterFilter.accessError(appWeb(), anonymous, USERS + "/accounts/me"));
        assertNull(AccessControlRouterFilter.customerIdFor(appWeb(), anonymous));
        assertEquals(401, SERVICE_CUSTOMER_LOGIN_REQUIRED_ERROR.getHttpStatus().value());
    }

    @Test
    public void routeRulesComeBeforeTheLoginRule() {
        CheckTokenResult anonymous = CheckTokenResult.valid(APP_CLIENT, null);
        assertEquals(SERVICE_ROUTE_FORBIDDEN_ERROR,
                AccessControlRouterFilter.accessError(appWeb(), anonymous, USERS + "/users/1"));
        assertEquals(SERVICE_INTERNAL_ROUTE_ERROR,
                AccessControlRouterFilter.accessError(appWeb(), CheckTokenResult.valid(APP_CLIENT, "customer:42"),
                        ORDERS + "/internal/x"));
    }

    @Test
    public void internalAccessCodesNeverForwardACustomer() {
        AccessControlRouterEntity internalCustomer = appWeb();
        internalCustomer.setInternalAccess(true);
        assertNull(AccessControlRouterFilter.customerIdFor(internalCustomer,
                CheckTokenResult.valid(APP_CLIENT, "customer:42")));
    }
}
