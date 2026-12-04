package com.huntercodexs.cinegate.order.config.router;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class RouterClientTest {

    private static final String ROUTER = "http://localhost:33001";

    private RestTemplate restTemplate;
    private MockRestServiceServer server;
    private InternalTokenProvider internalTokens;
    private RouterClient client;

    @Before
    public void setUp() {
        restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();
        internalTokens = mock(InternalTokenProvider.class);
        client = new RouterClient(restTemplate, ROUTER, "XYZ-123", internalTokens);
    }

    @After
    public void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static HttpHeaders internalHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        headers.set("Access-Code", "SYS-INTERNAL");
        return headers;
    }

    private static void currentRequest(String authorization, String accessCode) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", authorization);
        request.addHeader("Access-Code", accessCode);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    public void forwardsBearerAndAccessCodeOfCurrentRequest() {
        currentRequest("Bearer abc", "XYZ-456");

        HttpHeaders headers = client.forwardedHeaders();

        assertEquals("Bearer abc", headers.getFirst("Authorization"));
        assertEquals("XYZ-456", headers.getFirst("Access-Code"));
    }

    @Test
    public void defaultAccessCodeWithoutRequest() {
        HttpHeaders headers = client.forwardedHeaders();

        assertNull(headers.getFirst("Authorization"));
        assertEquals("XYZ-123", headers.getFirst("Access-Code"));
    }

    @Test
    public void exchangeUsesUserCredentialsWhenPresent() {
        currentRequest("Bearer user", "XYZ-456");
        server.expect(once(), requestTo(ROUTER + "/x/1"))
                .andExpect(header("Authorization", "Bearer user"))
                .andExpect(header("Access-Code", "XYZ-456"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        assertEquals("ok", client.exchange(HttpMethod.GET, "/x/{id}", null, String.class, 1).getBody());
        server.verify();
        verifyZeroInteractions(internalTokens);
    }

    @Test
    public void exchangeFallsBackToInternalAccountWithoutUserToken() {
        when(internalTokens.headers()).thenReturn(internalHeaders("svc"));
        server.expect(once(), requestTo(ROUTER + "/x"))
                .andExpect(header("Authorization", "Bearer svc"))
                .andExpect(header("Access-Code", "SYS-INTERNAL"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        assertEquals("ok", client.exchange(HttpMethod.GET, "/x", null, String.class).getBody());
        server.verify();
    }

    @Test
    public void exchangeInternalIgnoresUserCredentials() {
        currentRequest("Bearer user", "PTN-CINE-DEMO");
        when(internalTokens.headers()).thenReturn(internalHeaders("svc"));
        server.expect(once(), requestTo(ROUTER + "/api/internal/x"))
                .andExpect(header("Authorization", "Bearer svc"))
                .andExpect(header("Access-Code", "SYS-INTERNAL"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        client.exchangeInternal(HttpMethod.POST, "/api/internal/x", null, String.class);
        server.verify();
    }

    @Test
    public void exchangeInternalRetriesOnceWithFreshTokenAfter401() {
        when(internalTokens.headers()).thenReturn(internalHeaders("old"), internalHeaders("new"));
        server.expect(once(), requestTo(ROUTER + "/api/internal/x"))
                .andExpect(header("Authorization", "Bearer old"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(once(), requestTo(ROUTER + "/api/internal/x"))
                .andExpect(header("Authorization", "Bearer new"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        assertEquals("ok", client.exchangeInternal(HttpMethod.POST, "/api/internal/x", null, String.class).getBody());
        server.verify();
        verify(internalTokens).invalidate();
    }

    @Test
    public void extraHeadersGoWithUserAndInternalCredentials() {
        HttpHeaders extra = new HttpHeaders();
        extra.set("Idempotency-Key", "k-1");
        currentRequest("Bearer user", "XYZ-456");
        server.expect(once(), requestTo(ROUTER + "/x"))
                .andExpect(header("Authorization", "Bearer user"))
                .andExpect(header("Idempotency-Key", "k-1"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));
        client.exchangeWithHeaders(extra, HttpMethod.POST, "/x", null, String.class);
        server.verify();

        RequestContextHolder.resetRequestAttributes();
        server.reset();
        when(internalTokens.headers()).thenReturn(internalHeaders("svc"));
        server.expect(once(), requestTo(ROUTER + "/x"))
                .andExpect(header("Authorization", "Bearer svc"))
                .andExpect(header("Idempotency-Key", "k-1"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));
        client.exchangeWithHeaders(extra, HttpMethod.POST, "/x", null, String.class);
        server.verify();
    }

    @Test(expected = HttpClientErrorException.class)
    public void exchangeInternalDoesNotRetryOtherErrors() {
        when(internalTokens.headers()).thenReturn(internalHeaders("svc"));
        server.expect(once(), requestTo(ROUTER + "/api/internal/x")).andRespond(withStatus(HttpStatus.FORBIDDEN));

        client.exchangeInternal(HttpMethod.POST, "/api/internal/x", null, String.class);
    }

    @Test
    public void customerRequestsUseTheInternalAccount() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer customer-token");
        request.addHeader("Access-Code", "APP-WEB");
        request.addHeader(RouterClient.CUSTOMER_HEADER, "42");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(internalTokens.headers()).thenReturn(internalHeaders("svc"));
        server.expect(once(), requestTo(ROUTER + "/x"))
                .andExpect(header("Authorization", "Bearer svc"))
                .andExpect(header("Access-Code", "SYS-INTERNAL"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        assertEquals("ok", client.exchange(HttpMethod.GET, "/x", null, String.class).getBody());
        server.verify();
    }
}
