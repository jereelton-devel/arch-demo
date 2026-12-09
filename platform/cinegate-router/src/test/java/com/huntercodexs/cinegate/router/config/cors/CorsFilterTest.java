package com.huntercodexs.cinegate.router.config.cors;

import org.junit.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.servlet.FilterChain;
import javax.servlet.http.HttpServletResponse;
import java.util.Collections;

import static org.junit.Assert.*;

public class CorsFilterTest {

    private static final String APP = "http://localhost:4200";
    private final CorsFilter filter = new CorsFilter(" http://localhost:4200 , http://localhost:4300 ");

    private static MockHttpServletRequest preflight(String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/huntercodexs/api/v1/cinegate/orders");
        request.addHeader("Origin", origin);
        request.addHeader("Access-Control-Request-Method", "POST");
        request.addHeader("Access-Control-Request-Headers", "authorization,access-code,content-type");
        return request;
    }

    @Test
    public void preflightOfAnAllowedOriginIsAnsweredWithoutTheAccessControl() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(preflight(APP), response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(APP, response.getHeader("Access-Control-Allow-Origin"));
        assertTrue(response.getHeader("Access-Control-Allow-Headers").contains("Access-Code"));
        assertTrue(response.getHeader("Access-Control-Allow-Headers").contains("Idempotency-Key"));
        /*spec 040: the browser may send its own correlation id*/
        assertTrue(response.getHeader("Access-Control-Allow-Headers").contains("X-Correlation-Id"));
        assertTrue(response.getHeader("Access-Control-Allow-Methods").contains("PUT"));
        /*not forwarded to Zuul (no Access-Code in a preflight)*/
        assertNull(chain.getRequest());
    }

    @Test
    public void preflightOfAnotherOriginIsRefused() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(preflight("http://evil.example"), response, chain);

        assertEquals(403, response.getStatus());
        assertNull(response.getHeader("Access-Control-Allow-Origin"));
        assertNull(chain.getRequest());
    }

    @Test
    public void requestOfAnAllowedOriginGetsTheHeaderAndGoesOn() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/huntercodexs/api/v1/cinegate/partners");
        request.addHeader("Origin", "http://localhost:4300");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals("http://localhost:4300", response.getHeader("Access-Control-Allow-Origin"));
        assertEquals("Origin", response.getHeader("Vary"));
        assertSame(request, chain.getRequest());
        /*spec 036: the app reads the pagination headers of the order list*/
        assertEquals("X-Total-Count, X-Page, X-Correlation-Id", response.getHeader("Access-Control-Expose-Headers"));
    }

    @Test
    public void corsHeadersOfTheServiceAreDroppedSoTheBrowserGetsOneOrigin() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/huntercodexs/api/v1/cinegate/address");
        request.addHeader("Origin", APP);
        MockHttpServletResponse response = new MockHttpServletResponse();
        /*the proxied service answers with its own CORS headers (legacy @CrossOrigin of the POSTAL-CODE)*/
        FilterChain service = (req, res) -> {
            HttpServletResponse proxied = (HttpServletResponse) res;
            proxied.addHeader("Access-Control-Allow-Origin", "*");
            proxied.setHeader("access-control-allow-credentials", "true");
            proxied.addHeader("Content-Type", "application/json");
            proxied.setHeader("Vary", "Access-Control-Request-Method");
        };

        filter.doFilter(request, response, service);

        assertEquals(Collections.singletonList(APP), response.getHeaders("Access-Control-Allow-Origin"));
        assertNull(response.getHeader("Access-Control-Allow-Credentials"));
        assertEquals("application/json", response.getHeader("Content-Type"));
        assertEquals(java.util.Arrays.asList("Origin", "Access-Control-Request-Method"), response.getHeaders("Vary"));
    }

    @Test
    public void anotherOriginDoesNotGetTheWildcardOfTheService() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/huntercodexs/api/v1/cinegate/address");
        request.addHeader("Origin", "http://evil.example");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> ((HttpServletResponse) res).addHeader("Access-Control-Allow-Origin", "*"));

        assertNull(response.getHeader("Access-Control-Allow-Origin"));
    }

    @Test
    public void requestOfAnotherOriginGoesOnWithoutCorsHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/huntercodexs/api/v1/cinegate/partners");
        request.addHeader("Origin", "http://evil.example");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNull(response.getHeader("Access-Control-Allow-Origin"));
        assertSame(request, chain.getRequest());
    }

    @Test
    public void requestWithoutOriginIsUntouched() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/x");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNull(response.getHeader("Access-Control-Allow-Origin"));
        assertSame(request, chain.getRequest());
    }
}
