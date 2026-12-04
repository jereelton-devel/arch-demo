package com.huntercodexs.archdemo.router.config.filter;

import com.huntercodexs.archdemo.router.config.filter.model.AccessControlRouterEntity;
import com.huntercodexs.archdemo.router.config.filter.repository.AccessControlRouterRepository;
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

import static com.huntercodexs.archdemo.router.config.filter.CustomerAccessRulesTest.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Spec 015: the whole pre filter (run) with the AUTHORIZATOR (check_token), the service status check and the
 * Access-Code table mocked.
 */
public class AccessControlRouterFilterFlowTest {

    private static final String CHECK_TOKEN = "/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/check_token";
    private static final String PARTNER_BASIC =
            "YXJjaF9kZW1vX3BhcnRuZXJfY2luZV9kZW1vOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTc3Nzc3Nzc3Nzc3Nw==";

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
                "/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/token");
        ReflectionTestUtils.setField(filter, "uriCheckToken", CHECK_TOKEN);
        ReflectionTestUtils.setField(filter, "urlAuthorizator", "http://localhost:33001");
        ReflectionTestUtils.setField(filter, "basicAuthRequestCheckServiceStatus", "user:pass");
        ReflectionTestUtils.setField(filter, "statusCheckBaseUrl", "http://localhost:33001");

        when(restTemplate.exchange(endsWith("/arch-demo-status"), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(String.class))).thenReturn(ResponseEntity.ok("alive"));

        when(repository.findByAccessCode("APP-WEB")).thenReturn(appWeb());
        when(repository.findByAccessCode("XYZ-123")).thenReturn(operatorCode());
        AccessControlRouterEntity partner = new AccessControlRouterEntity();
        partner.setBasicAuth(PARTNER_BASIC);
        partner.setPartnerCode("CINE-DEMO");
        partner.setAllowedRoutes("/huntercodexs/arch-demo/service-partner-integration/");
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
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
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
        token("customer-token", APP_CLIENT, "customer:42");
        RequestContext ctx = call("POST", ORDERS, "APP-WEB", "customer-token");
        assertTrue(ctx.sendZuulResponse());
        assertEquals("42", ctx.getZuulRequestHeaders().get("x-customer-id"));
        assertNull(ctx.getZuulRequestHeaders().get("x-partner-code"));
    }

    @Test
    public void clientCannotSendXCustomerId() {
        token("customer-token", APP_CLIENT, "customer:42");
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
        token("customer-token", APP_CLIENT, "customer:42");
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "customer-token"), 401, 50014);
    }

    @Test
    public void appAccessCodeOutsideItsRoutes() {
        token("customer-token", APP_CLIENT, "customer:42");
        assertRejected(call("GET", USERS + "/users", "APP-WEB", "customer-token"), 403, 50009);
    }

    @Test
    public void operatorAndPartnerFlowsAreUnchanged() {
        token("operator-token", OPERATOR_CLIENT, "OAUTH2DEMO_USER");
        RequestContext operator = call("GET", USERS + "/users", "XYZ-123", "operator-token");
        assertTrue(operator.sendZuulResponse());
        assertTrue(operator.getZuulRequestHeaders().isEmpty());

        token("partner-token", "arch_demo_partner_cine_demo", null);
        RequestContext partner = call("GET", "/huntercodexs/arch-demo/service-partner-integration/api/partners/me",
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
        token("customer-token", APP_CLIENT, "customer:42");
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
        verify(restTemplate).exchange(eq("http://localhost:33001" + ORDERS + "/arch-demo-status"), eq(HttpMethod.GET),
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
        RequestContext ctx = call("GET", "/huntercodexs/arch-demo/service-order/swagger-ui/index.html", null, null);
        assertTrue(ctx.sendZuulResponse());
        verifyZeroInteractions(repository);
    }
}
