package com.huntercodexs.archdemo.router.config.filter;

import com.huntercodexs.archdemo.router.config.filter.model.AccessControlRouterEntity;
import com.huntercodexs.archdemo.router.config.filter.repository.AccessControlRouterRepository;
import com.netflix.zuul.context.RequestContext;
import net.minidev.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static com.huntercodexs.archdemo.router.config.filter.CustomerAccessRulesTest.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Spec 002 (R3): the whole pre filter (run) for the operator, partner and internal flows: shortcuts without
 * Access-Code, the service status check (50001-50006), the Access-Code table, the check_token errors (50002-50007)
 * and the route rules (50009, 50011). The customer flows of the spec 015 are in AccessControlRouterFilterFlowTest.
 */
public class AccessControlRouterFilterChecksFlowTest {

    private static final String ROUTER = "http://localhost:33001";
    private static final String TOKEN_URI = "/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/token";
    private static final String CHECK_TOKEN = "/huntercodexs/arch-demo/service-authorizator/api/rest/oauth/v1/oauth/check_token";
    private static final String PARTNERS = "/huntercodexs/arch-demo/service-partner-integration/api/partners";
    private static final String INTERNAL_CALLBACK =
            "/huntercodexs/arch-demo/service-order/api/internal/orders/1/payment-events";
    private static final String PARTNER_BASIC = basic("arch_demo_partner_cine_demo:secret");
    private static final String INTERNAL_BASIC = basic("arch_demo_internal:secret");

    private RestTemplate restTemplate;
    private AccessControlRouterRepository repository;
    private AccessControlRouterFilter filter;

    private static String basic(String credential) {
        return Base64.getEncoder().encodeToString(credential.getBytes(StandardCharsets.UTF_8));
    }

    @Before
    public void setUp() {
        restTemplate = mock(RestTemplate.class);
        repository = mock(AccessControlRouterRepository.class);
        filter = new AccessControlRouterFilter();
        ReflectionTestUtils.setField(filter, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(filter, "accessControlRouterRepository", repository);
        ReflectionTestUtils.setField(filter, "uriToken", TOKEN_URI);
        ReflectionTestUtils.setField(filter, "uriCheckToken", CHECK_TOKEN);
        ReflectionTestUtils.setField(filter, "urlAuthorizator", ROUTER);
        ReflectionTestUtils.setField(filter, "basicAuthRequestCheckServiceStatus", "eureka:secret");
        ReflectionTestUtils.setField(filter, "statusCheckBaseUrl", ROUTER);

        serviceStatus(ResponseEntity.ok("alive"));

        when(repository.findByAccessCode("XYZ-123")).thenReturn(operatorCode());

        AccessControlRouterEntity partner = new AccessControlRouterEntity();
        partner.setAccessCode("PTN-CINE-DEMO");
        partner.setBasicAuth(PARTNER_BASIC);
        partner.setPartnerCode(" CINE-DEMO ");
        partner.setAllowedRoutes("/huntercodexs/arch-demo/service-partner-integration/");
        when(repository.findByAccessCode("PTN-CINE-DEMO")).thenReturn(partner);

        AccessControlRouterEntity internal = new AccessControlRouterEntity();
        internal.setAccessCode("SYS-INTERNAL");
        internal.setBasicAuth(INTERNAL_BASIC);
        internal.setInternalAccess(true);
        internal.setPartnerCode("CINE-DEMO");
        when(repository.findByAccessCode("SYS-INTERNAL")).thenReturn(internal);

        token("operator-token", OPERATOR_CLIENT, "OAUTH2DEMO_USER");
        token("partner-token", "arch_demo_partner_cine_demo", null);
        token("internal-token", "arch_demo_internal", null);
    }

    @After
    public void tearDown() {
        RequestContext.getCurrentContext().unset();
    }

    private void serviceStatus(ResponseEntity<String> response) {
        when(restTemplate.exchange(endsWith("/arch-demo-status"), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(String.class))).thenReturn(response);
    }

    private void serviceStatusFails(RuntimeException error) {
        when(restTemplate.exchange(endsWith("/arch-demo-status"), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(String.class))).thenThrow(error);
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

    private void checkTokenFails(String token, RuntimeException error) {
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(JSONObject.class), eq(token)))
                .thenThrow(error);
    }

    private RequestContext call(String method, String uri, String accessCode, String token, String... headers) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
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
        Object result = filter.run();
        /*run() returns null when it forwards and the context itself when it rejects*/
        assertSame(ctx.sendZuulResponse() ? null : ctx, result);
        return ctx;
    }

    private static void assertForwarded(RequestContext ctx) {
        assertTrue(ctx.getResponseBody(), ctx.sendZuulResponse());
        assertNull(ctx.getResponseBody());
    }

    private static void assertRejected(RequestContext ctx, int status, int code) {
        assertFalse(ctx.sendZuulResponse());
        assertEquals(status, ctx.getResponseStatusCode());
        assertTrue(ctx.getResponseBody(), ctx.getResponseBody().startsWith("{\"code\":" + code + ","));
        assertEquals("application/json", ctx.getResponse().getContentType());
        assertTrue(ctx.getZuulRequestHeaders().isEmpty());
    }

    private void verifyStatusCheckOnly() {
        verify(restTemplate).exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(String.class));
        verifyNoMoreInteractions(restTemplate);
        verifyZeroInteractions(repository);
    }

    /* ---------- before any call ---------- */

    @Test
    public void suspiciousPathsAreRejectedBeforeAnyCall() {
        assertRejected(call("GET", "/api-docs;x=/../huntercodexs/arch-demo/service-users/api/users",
                "XYZ-123", "operator-token"), 400, 50008);
        assertRejected(call("GET", USERS + "/users%2F1", "XYZ-123", "operator-token"), 400, 50008);
        assertRejected(call("GET", USERS + "/../service-order/api/orders", "XYZ-123", "operator-token"), 400, 50008);
        verifyZeroInteractions(restTemplate, repository);
    }

    @Test
    public void clientCannotSendXPartnerCode() {
        assertRejected(call("GET", PARTNERS + "/me", "PTN-CINE-DEMO", "partner-token",
                "X-Partner-Code", "OTHER"), 400, 50010);
        verifyZeroInteractions(restTemplate, repository);
    }

    /* ---------- shortcuts without Access-Code nor token ---------- */

    @Test
    public void documentationIsForwardedWithoutAccessCode() {
        assertForwarded(call("GET", "/api-docs", null, null));
        assertForwarded(call("GET", "/api-docs/service-users", null, null));
        assertForwarded(call("GET", "/huntercodexs/arch-demo/service-users/swagger-ui/index.html", null, null));
        verifyZeroInteractions(restTemplate, repository);
    }

    @Test
    public void statusOfAServiceIsForwardedWithoutAccessCode() {
        assertForwarded(call("GET", USERS + "/users/arch-demo-status", null, null));
        verifyZeroInteractions(restTemplate, repository);
    }

    @Test
    public void tokenRequestOnlyNeedsTheServiceUp() {
        assertForwarded(call("POST", TOKEN_URI, null, null));
        verify(restTemplate).exchange(eq(ROUTER + TOKEN_URI + "/arch-demo-status"), eq(HttpMethod.GET),
                any(HttpEntity.class), eq(String.class));
        verifyStatusCheckOnly();
    }

    /* ---------- service status (ServiceStatusMessagesSetup) ---------- */

    @Test
    public void statusCheckSendsTheEurekaCredentialToTheRouter() {
        assertForwarded(call("GET", USERS + "/users", "XYZ-123", "operator-token"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<String>> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(ROUTER + USERS + "/users/arch-demo-status"), eq(HttpMethod.GET),
                entity.capture(), eq(String.class));
        assertEquals("Basic " + basic("eureka:secret"), entity.getValue().getHeaders().getFirst("Authorization"));
        assertNull(entity.getValue().getHeaders().getFirst("Access-Code"));
    }

    @Test
    public void serviceThatDoesNotAnswerAliveIsRejected() {
        serviceStatus(ResponseEntity.ok(""));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "operator-token"), 401, 50001);
        verifyStatusCheckOnly();
    }

    @Test
    public void serviceStatusBadRequest() {
        serviceStatusFails(new HttpClientErrorException(HttpStatus.BAD_REQUEST));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "operator-token"), 400, 50002);
        verifyStatusCheckOnly();
    }

    @Test
    public void serviceWithoutStatusEndpoint() {
        serviceStatusFails(new HttpClientErrorException(HttpStatus.NOT_FOUND));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "operator-token"), 404, 50003);
    }

    @Test
    public void serviceStatusInternalError() {
        serviceStatusFails(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "operator-token"), 500, 50004);
    }

    @Test
    public void serviceUnavailable() {
        serviceStatusFails(new HttpServerErrorException(HttpStatus.BAD_GATEWAY));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "operator-token"), 502, 50005);
    }

    @Test
    public void serviceStatusUnknownError() {
        serviceStatusFails(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "operator-token"), 501, 50006);
    }

    @Test
    public void serviceStatusNetworkError() {
        serviceStatusFails(new ResourceAccessException("Connection refused"));
        assertRejected(call("POST", TOKEN_URI, null, null), 501, 50006);
        verifyStatusCheckOnly();
    }

    /* ---------- Access-Code ---------- */

    @Test
    public void unknownAccessCode() {
        RequestContext ctx = call("GET", USERS + "/users", "NOPE-000", "operator-token");
        assertRejected(ctx, 401, 50001);
        assertTrue(ctx.getResponseBody().contains("invalid access code NOPE-000"));
        verify(restTemplate, never()).postForEntity(anyString(), any(), any(), any(Object[].class));
    }

    @Test
    public void missingAccessCode() {
        assertRejected(call("GET", USERS + "/users", null, "operator-token"), 401, 50001);
        verify(repository).findByAccessCode(null);
        verify(restTemplate, never()).postForEntity(anyString(), any(), any(), any(Object[].class));
    }

    /* ---------- check_token (RouterMessagesSetup) ---------- */

    @Test
    public void checkTokenGoesThroughTheRouterWithTheClientOfTheAccessCode() {
        assertForwarded(call("GET", USERS + "/users", " XYZ-123 ", "operator-token"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<String>> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(eq(ROUTER + CHECK_TOKEN + "?token={token}"), entity.capture(),
                eq(JSONObject.class), eq("operator-token"));
        assertEquals("Basic " + OPERATOR_BASIC, entity.getValue().getHeaders().getFirst("Authorization"));
        assertEquals("XYZ-123", entity.getValue().getHeaders().getFirst("Access-Code"));
    }

    @Test
    public void checkTokenCallIsNotValidatedAgain() {
        assertForwarded(call("POST", CHECK_TOKEN, "XYZ-123", null));
        verify(repository).findByAccessCode("XYZ-123");
        verify(restTemplate, never()).postForEntity(anyString(), any(), any(), any(Object[].class));
    }

    @Test
    public void invalidToken() {
        checkTokenFails("bad", new HttpClientErrorException(HttpStatus.BAD_REQUEST));
        RequestContext ctx = call("GET", USERS + "/users", "XYZ-123", "bad");
        assertRejected(ctx, 401, 50002);
        assertTrue(ctx.getResponseBody().contains("invalid access token bad"));
    }

    @Test
    public void missingToken() {
        checkTokenFails(null, new HttpClientErrorException(HttpStatus.BAD_REQUEST));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", null), 401, 50002);
    }

    @Test
    public void checkTokenWithoutBody() {
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(JSONObject.class), eq("empty")))
                .thenReturn(ResponseEntity.ok().build());
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "empty"), 401, 50002);
    }

    @Test
    public void checkTokenNotFound() {
        checkTokenFails("t", new HttpClientErrorException(HttpStatus.NOT_FOUND));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "t"), 404, 50004);
    }

    @Test
    public void checkTokenInternalError() {
        checkTokenFails("t", new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "t"), 500, 50005);
    }

    @Test
    public void checkTokenBadGateway() {
        checkTokenFails("t", new HttpServerErrorException(HttpStatus.BAD_GATEWAY));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "t"), 502, 50006);
    }

    @Test
    public void checkTokenUnknownError() {
        checkTokenFails("t", new HttpClientErrorException(HttpStatus.UNAUTHORIZED));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "t"), 501, 50007);
    }

    @Test
    public void checkTokenNetworkError() {
        checkTokenFails("t", new ResourceAccessException("Connection refused"));
        assertRejected(call("GET", USERS + "/users", "XYZ-123", "t"), 501, 50007);
    }

    /* ---------- route rules and forwarded headers ---------- */

    @Test
    public void operatorIsForwardedWithoutIdentityHeaders() {
        RequestContext ctx = call("GET", USERS + "/users/1", "XYZ-123", "operator-token");
        assertForwarded(ctx);
        assertTrue(ctx.getZuulRequestHeaders().isEmpty());
    }

    @Test
    public void internalRouteWithAnOperatorAccessCode() {
        assertRejected(call("POST", INTERNAL_CALLBACK, "XYZ-123", "operator-token"), 403, 50011);
    }

    @Test
    public void internalRouteWithAPartnerAccessCode() {
        assertRejected(call("POST", "/huntercodexs/arch-demo/service-partner-integration/api/internal/x",
                "PTN-CINE-DEMO", "partner-token"), 403, 50011);
    }

    @Test
    public void internalAccessCodeReachesInternalRoutesAndNeverActsAsAPartner() {
        RequestContext ctx = call("POST", INTERNAL_CALLBACK, "SYS-INTERNAL", "internal-token");
        assertForwarded(ctx);
        assertTrue(ctx.getZuulRequestHeaders().isEmpty());
    }

    @Test
    public void partnerOutsideItsRoutes() {
        assertRejected(call("GET", USERS + "/users", "PTN-CINE-DEMO", "partner-token"), 403, 50009);
        assertRejected(call("GET", "/huntercodexs/arch-demo/service-partner-integrationx/api", "PTN-CINE-DEMO",
                "partner-token"), 403, 50009);
    }

    @Test
    public void partnerReceivesItsCodeFromTheRouter() {
        RequestContext ctx = call("GET", PARTNERS + "/me", "PTN-CINE-DEMO", "partner-token");
        assertForwarded(ctx);
        assertEquals("CINE-DEMO", ctx.getZuulRequestHeaders().get("x-partner-code"));
        assertEquals(1, ctx.getZuulRequestHeaders().size());
    }

    @Test
    public void tokenOfTheOperatorWithThePartnerAccessCode() {
        assertRejected(call("GET", PARTNERS + "/me", "PTN-CINE-DEMO", "operator-token"), 401, 50014);
    }
}
