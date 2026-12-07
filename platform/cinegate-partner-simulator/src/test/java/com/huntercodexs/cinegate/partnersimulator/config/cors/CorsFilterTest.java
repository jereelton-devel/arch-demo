package com.huntercodexs.cinegate.partnersimulator.config.cors;

import org.junit.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.Assert.*;

/** CORS of the simulator for the Cine Demo app (spec 034). */
public class CorsFilterTest {

    private static final String APP = "http://localhost:4300";
    private final CorsFilter filter = new CorsFilter(APP + ", http://other-allowed:1");

    private static MockHttpServletRequest preflight(String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/partner-simulator/api/showtimes");
        request.addHeader("Origin", origin);
        request.addHeader("Access-Control-Request-Method", "GET");
        request.addHeader("Access-Control-Request-Headers", "x-api-key");
        return request;
    }

    @Test
    public void preflightOfTheAppIsAnsweredBeforeTheApiKey() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(preflight(APP), response, chain);
        assertEquals(200, response.getStatus());
        assertNull("the preflight does not reach the API", chain.getRequest());
        assertEquals(APP, response.getHeader("Access-Control-Allow-Origin"));
        assertTrue(response.getHeader("Access-Control-Allow-Headers").contains("X-Api-Key"));
        assertTrue(response.getHeader("Access-Control-Allow-Headers").contains("X-Back-Office"));
        assertEquals("1800", response.getHeader("Access-Control-Max-Age"));
    }

    @Test
    public void preflightOfAnotherOriginIsRefused() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(preflight("http://evil.example"), response, new MockFilterChain());
        assertEquals(403, response.getStatus());
        assertNull(response.getHeader("Access-Control-Allow-Origin"));
    }

    @Test
    public void requestOfTheAppGetsTheOriginAndGoesOn() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/partner-simulator/checkout/charges/x");
        request.addHeader("Origin", "http://other-allowed:1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertNotNull(chain.getRequest());
        assertEquals("http://other-allowed:1", response.getHeader("Access-Control-Allow-Origin"));
        assertEquals("Origin", response.getHeader("Vary"));
    }

    @Test
    public void serverToServerCallsAreUntouched() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/partner-simulator/api/showtimes");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertNotNull(chain.getRequest());
        assertNull(response.getHeader("Access-Control-Allow-Origin"));
    }
}
