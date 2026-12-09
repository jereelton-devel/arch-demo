package com.huntercodexs.cinegate.router.config.filter;

import com.huntercodexs.cinegate.router.config.filter.model.AccessControlRouterEntity;
import com.huntercodexs.cinegate.router.config.filter.repository.AccessControlRouterRepository;
import com.netflix.zuul.context.RequestContext;
import net.minidev.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import static com.huntercodexs.cinegate.router.config.filter.CustomerAccessRulesTest.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Spec 015: the whole pre filter (run) with the AUTHORIZATOR (check_token), the service status check and the
 * Access-Code table mocked.
 */
public class AccessControlRouterFilterFlowTest {

    private static final String CHECK_TOKEN = "/huntercodexs/api/v1/cinegate/oauth/check_token";
    private static final String PARTNER_BASIC =
            "Y2luZWdhdGVfcGFydG5lcl9jaW5lX2RlbW86MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNzc3Nzc3Nzc3Nzc3";

    private RestTemplate restTemplate;
    private AccessControlRouterRepository repository;
    private AccessControlRouterFilter filter;

    @Before
    public void setUp() {
        restTemplate = mock(RestTemplate.class);
        repository = mock(AccessControlRouterRepository.class);
        filter = new AccessControlRouterFilter();
        ReflectionTestUtils.setField(filter, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(filter, "accessControlRouterRepository", repository);
        ReflectionTestUtils.setField(filter, "uriToken",
                "/huntercodexs/api/v1/cinegate/oauth/token");
        ReflectionTestUtils.setField(filter, "uriCheckToken", CHECK_TOKEN);
        ReflectionTestUtils.setField(filter, "urlAuthorizator", "http://localhost:33001");
        ReflectionTestUtils.setField(filter, "basicAuthRequestCheckServiceStatus", "user:pass");
        ReflectionTestUtils.setField(filter, "statusCheckBaseUrl", "http://localhost:33001");
        filter.setAdminAllowedNetworks("127.0.0.0/8,::1/128,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16");

        when(restTemplate.exchange(endsWith("/cinegate-status"), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(String.class))).thenReturn(ResponseEntity.ok("alive"));

        when(repository.findByAccessCode("APP-WEB")).thenReturn(appWeb());
        when(repository.findByAccessCode("XYZ-123")).thenReturn(operatorCode());
        AccessControlRouterEntity partner = new AccessControlRouterEntity();
        partner.setBasicAuth(PARTNER_BASIC);
        partner.setPartnerCode("CINE-DEMO");
        partner.setAllowedRoutes("/huntercodexs/api/v1/cinegate/partners");
        when(repository.findByAccessCode("PTN-CINE-DEMO")).thenReturn(partner);
    }

    @After
    public void tearDown() {
        RequestContext.getCurrentContext().unset();
    }

    private void token(String token, String clientId, String userName) {
        JSONObject body = new JSONObject();
        body.appendField("client_id", clientId);
        if (userName != null) {
            body.appendField("user_name", userName);
        }
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(JSONObject.class), eq(token)))
                .thenReturn(ResponseEntity.ok(body));
    }

    private RequestContext call(String method, String path, String accessCode, String token, String... headers) {
        return callFrom("127.0.0.1", method, path, accessCode, token, headers);
    }

    private RequestContext callFrom(String remoteAddr, String method, String path, String accessCode, String token,
                                    String... headers) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(remoteAddr);
        request.setServerName("localhost");
        request.setServerPort(33001);
        if (accessCode != null) {
            request.addHeader("Access-Code", accessCode);
        }
        if (token != null) {
            request.addHeader("Authorization", "Bearer " + token);
        }
        for (int i = 0; i < headers.length; i += 2) {
            request.addHeader(headers[i], headers[i + 1]);
        }
        RequestContext ctx = RequestContext.getCurrentContext();
        ctx.clear();
        ctx.setRequest(request);
        ctx.setResponse(new MockHttpServletResponse());
        filter.run();
        return ctx;
    }

    private static void assertRejected(RequestContext ctx, int status, int code) {
        assertFalse(ctx.sendZuulResponse());
        assertEquals(status, ctx.getResponseStatusCode());
        assertTrue(ctx.getResponseBody(), ctx.getResponseBody().contains("\"code\":" + code));
        assertNull(ctx.getZuulRequestHeaders().get("x-customer-id"));
    }

    @Test
    public void loggedCustomerIsForwardedAsXCustomerId() {
        token("customer-token", APP_CLIENT, "customer:00000000-0000-4000-8000-000000000042");
        RequestContext ctx = call("POST", ORDERS, "APP-WEB", "customer-token");
        assertTrue(ctx.sendZuulResponse());
        assertEquals("00000000-0000-4000-8000-000000000042", ctx.getZuulRequestHeaders().get("x-customer-id"));
        assertNull(ctx.getZuulRequestHeaders().get("x-partner-code"));
    }

    @Test
    public void clientCannotSendXCustomerId() {
        token("customer-token", APP_CLIENT, "customer:00000000-0000-4000-8000-000000000042");
        assertRejected(call("POST", ORDERS, "APP-WEB", "customer-token", "X-Customer-Id", "7"), 400, 50012);
        verifyZeroInteractions(repository);
    }

    @Test
    public void anonymousTokenOnACustomerRoute() {
        token("anonymous-token", APP_CLIENT, null);
        assertRejected(call("POST", ORDERS, "APP-WEB", "anonymous-token"), 401, 50013);
    }

    @Test
    public void anonymousTokenOnSignUpIsForwardedWithoutCustomer() {
        token("anonymous-token", APP_CLIENT, null);
        RequestContext ctx = call("POST", USERS + "/accounts/sign-up", "APP-WEB", "anonymous-token");
        assertTrue(ctx.sendZuulResponse());
        assertNull(ctx.getZuulRequestHeaders().get("x-customer-id"));
    }

    @Test
    public void operatorTokenWithTheAppAccessCode() {
        token("operator-token", OPERATOR_CLIENT, "OAUTH2DEMO_USER");
        assertRejected(call("GET", ORDERS, "APP-WEB", "operator-token"), 401, 50014);
    }

    @Test
    public void customerTokenWithAnOperatorAccessCode() {
        token("customer-token", APP_CLIENT, "customer:00000000-0000-4000-8000-000000000042");
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "customer-token"), 401, 50014);
    }

    @Test
    public void appAccessCodeOutsideItsRoutes() {
        token("customer-token", APP_CLIENT, "customer:00000000-0000-4000-8000-000000000042");
        assertRejected(call("GET", USERS + "/users", "APP-WEB", "customer-token"), 403, 50009);
    }

    @Test
    public void operatorAndPartnerFlowsAreUnchanged() {
        token("operator-token", OPERATOR_CLIENT, "OAUTH2DEMO_USER");
        RequestContext operator = call("GET", USERS + "/users", "XYZ-123", "operator-token");
        assertTrue(operator.sendZuulResponse());
        assertTrue(operator.getZuulRequestHeaders().isEmpty());

        token("partner-token", "cinegate_partner_cine_demo", null);
        RequestContext partner = call("GET", "/huntercodexs/api/v1/cinegate/partners/me",
                "PTN-CINE-DEMO", "partner-token");
        assertTrue(partner.sendZuulResponse());
        assertEquals("CINE-DEMO", partner.getZuulRequestHeaders().get("x-partner-code"));
        assertNull(partner.getZuulRequestHeaders().get("x-customer-id"));
    }

    @Test
    public void invalidTokenKeepsItsCode() {
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(JSONObject.class), eq("bad")))
                .thenThrow(new HttpClientErrorException(HttpStatus.BAD_REQUEST));
        assertRejected(call("GET", ORDERS, "APP-WEB", "bad"), 401, 50002);
    }

    /*Spec 002, B1: the status check never goes to the host of the request (Host header) with the Eureka credential*/
    @Test
    public void statusCheckIgnoresTheHostHeaderOfTheRequest() {
        token("customer-token", APP_CLIENT, "customer:00000000-0000-4000-8000-000000000042");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", ORDERS);
        request.setServerName("attacker.example");
        request.setServerPort(80);
        request.addHeader("Host", "attacker.example");
        request.addHeader("Access-Code", "APP-WEB");
        request.addHeader("Authorization", "Bearer customer-token");
        RequestContext ctx = RequestContext.getCurrentContext();
        ctx.clear();
        ctx.setRequest(request);
        ctx.setResponse(new MockHttpServletResponse());
        filter.run();

        assertTrue(ctx.sendZuulResponse());
        verify(restTemplate).exchange(eq("http://localhost:33001" + ORDERS + "/cinegate-status"), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(String.class));
        verify(restTemplate, never()).exchange(contains("attacker.example"), any(HttpMethod.class),
                any(HttpEntity.class), eq(String.class));
    }

    /*Spec 002, B2: "swagger-ui" inside a service route is not a documentation shortcut (needs Access-Code/token)*/
    @Test
    public void swaggerUiInsideAnApiRouteIsNotADocumentationShortcut() {
        RequestContext ctx = call("GET", ORDERS + "/swagger-ui/x", null, null);
        assertRejected(ctx, 401, 50001);
    }

    @Test
    public void documentationOfAServiceIsForwardedWithoutAccessCode() {
        RequestContext ctx = call("GET", "/huntercodexs/api/v1/cinegate/docs/cinegate-order/swagger-ui/index.html", null, null);
        assertTrue(ctx.sendZuulResponse());
        verifyZeroInteractions(repository);
    }

    /*Spec 038: the Spring Boot Admin of the discovery goes through without Access-Code, token or status check,
    keeping the basic auth of the browser for the discovery*/
    @Test
    public void springBootAdminIsForwardedWithoutAccessCodeOrStatusCheck() {
        RequestContext ui = call("GET", "/admin", null, null, "Authorization", "Basic dXNlcjpwd2Q=");
        assertTrue(ui.sendZuulResponse());
        RequestContext api = call("GET", "/admin/applications", null, null);
        assertTrue(api.sendZuulResponse());
        verifyZeroInteractions(repository, restTemplate);
    }

    @Test
    public void springBootAdminShortcutKeepsThePathProtections() {
        assertRejected(call("GET", "/admin;x=1/applications", null, null), 400, 50008);
        assertRejected(call("GET", "/admin/../huntercodexs/api/v1/cinegate/orders", null, null), 400, 50008);
        verifyZeroInteractions(repository, restTemplate);
    }

    @Test
    public void pathThatOnlyStartsWithAdminIsNotTheShortcut() {
        RequestContext ctx = call("GET", "/administrator", null, null);
        assertFalse(ctx.sendZuulResponse());
    }

    /*Spec 041: the public short link goes through without Access-Code, token or status check, from any network*/
    @Test
    public void shortLinkIsForwardedWithoutAccessCodeOrStatusCheck() {
        assertTrue(call("GET", "/s/Ab3dE6gH9jK2", null, null).sendZuulResponse());
        assertTrue(call("HEAD", "/s/Ab3dE6gH9jK2", null, null).sendZuulResponse());
        assertTrue(callFrom("203.0.113.9", "GET", "/s/Ab3dE6gH9jK2", null, null).sendZuulResponse());
        verifyZeroInteractions(repository, restTemplate);
    }

    @Test
    public void shortLinkShortcutKeepsThePathAndIdentityProtections() {
        assertRejected(call("GET", "/s/Ab3dE6gH9jK2;x=1", null, null), 400, 50008);
        assertRejected(call("GET", "/s/../huntercodexs/api/v1/cinegate/orders", null, null), 400, 50008);
        assertRejected(call("GET", "/s/Ab3dE6gH9jK2", null, null, "X-Customer-Id",
                "0b8f8a52-3c1e-4e0f-9d6a-0d3c0a1f2b3c"), 400, 50012);
        verifyZeroInteractions(repository, restTemplate);
    }

    @Test
    public void pathThatOnlyStartsWithSIsNotTheShortcut() {
        assertFalse(call("GET", "/s", null, null).sendZuulResponse());
        assertFalse(call("GET", "/short/Ab3dE6gH9jK2", null, null).sendZuulResponse());
    }

    /*Spec 039 (R6): the Admin only from the allowed networks, by the address of the connection*/
    @Test
    public void springBootAdminIsForwardedFromAPrivateNetwork() {
        assertTrue(callFrom("192.168.15.26", "GET", "/admin/applications", null, null).sendZuulResponse());
        assertTrue(callFrom("::1", "GET", "/admin", null, null).sendZuulResponse());
        verifyZeroInteractions(repository, restTemplate);
    }

    @Test
    public void springBootAdminFromAnotherNetworkIsForbidden() {
        RequestContext ctx = callFrom("203.0.113.9", "GET", "/admin", null, null);
        assertRejected(ctx, 403, 50015);
        assertTrue(ctx.getResponseBody(), ctx.getResponseBody().contains("admin not allowed from this network"));
        verifyZeroInteractions(repository, restTemplate);
    }

    @Test
    public void xForwardedForOfTheClientIsNotTrusted() {
        assertRejected(callFrom("203.0.113.9", "GET", "/admin/applications", null, null,
                "X-Forwarded-For", "127.0.0.1"), 403, 50015);
    }

    @Test
    public void withoutAllowedNetworksTheAdminIsClosed() {
        filter.setAdminAllowedNetworks("");
        assertRejected(call("GET", "/admin", null, null), 403, 50015);
    }

    @Test
    public void otherRoutesDoNotDependOnTheAdminNetworks() {
        RequestContext ctx = callFrom("203.0.113.9", "GET",
                "/huntercodexs/api/v1/cinegate/docs/cinegate-order/swagger-ui/index.html", null, null);
        assertTrue(ctx.sendZuulResponse());
    }
}
