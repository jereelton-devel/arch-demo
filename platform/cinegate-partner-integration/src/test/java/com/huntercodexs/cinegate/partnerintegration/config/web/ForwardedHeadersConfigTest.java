package com.huntercodexs.cinegate.partnerintegration.config.web;

import org.junit.Test;
import org.springframework.core.Ordered;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.ForwardedHeaderFilter;

import javax.servlet.http.HttpServletRequest;

import static org.junit.Assert.assertEquals;

/**
 * Spec 039 (R10): behind the ROUTER the request URL (used by the springdoc for the server of the Swagger UI) is the
 * one of the ROUTER; without the headers it stays the one of the instance.
 */
public class ForwardedHeadersConfigTest {

    private final FilterRegistrationBean<ForwardedHeaderFilter> registration =
            new ForwardedHeadersConfig().forwardedHeaderFilter();

    private String requestUrl(MockHttpServletRequest request) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        registration.getFilter().doFilter(request, new MockHttpServletResponse(), chain);
        return ((HttpServletRequest) chain.getRequest()).getRequestURL().toString();
    }

    private static MockHttpServletRequest instanceRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api-docs/cinegate-partner-integration");
        request.setServerName("127.0.0.1");
        request.setServerPort(43677);
        return request;
    }

    @Test
    public void throughTheRouterTheRequestUrlIsTheRouter() throws Exception {
        MockHttpServletRequest request = instanceRequest();
        request.addHeader("X-Forwarded-Host", "localhost:33001");
        request.addHeader("X-Forwarded-Port", "33001");
        request.addHeader("X-Forwarded-Proto", "http");
        assertEquals("http://localhost:33001/api-docs/cinegate-partner-integration", requestUrl(request));
    }

    @Test
    public void withoutTheHeadersTheRequestUrlIsTheInstance() throws Exception {
        assertEquals("http://127.0.0.1:43677/api-docs/cinegate-partner-integration", requestUrl(instanceRequest()));
    }

    @Test
    public void runsBeforeAnyOtherFilter() {
        assertEquals(Ordered.HIGHEST_PRECEDENCE, registration.getOrder());
    }
}
