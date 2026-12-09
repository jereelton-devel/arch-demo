package com.huntercodexs.banksimulator.config;

import com.huntercodexs.banksimulator.config.cors.CorsFilter;
import org.junit.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Only the bank app (Banco Demo) calls the bank from the browser. */
public class CorsFilterTest {

    private final CorsFilter filter = new CorsFilter("http://localhost:4400");

    private MockHttpServletResponse preflight(String origin) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/bank-simulator/api/pix/payments");
        request.addHeader("Origin", origin);
        request.addHeader("Access-Control-Request-Method", "POST");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    public void bankAppAllowedOtherOriginsRefused() throws Exception {
        MockHttpServletResponse allowed = preflight("http://localhost:4400");
        assertEquals(200, allowed.getStatus());
        assertEquals("http://localhost:4400", allowed.getHeader("Access-Control-Allow-Origin"));
        assertEquals("Authorization, Content-Type, Idempotency-Key, X-Correlation-Id",
                allowed.getHeader("Access-Control-Allow-Headers"));

        MockHttpServletResponse refused = preflight("http://localhost:4300");
        assertEquals(403, refused.getStatus());
        assertNull(refused.getHeader("Access-Control-Allow-Origin"));
    }
}
