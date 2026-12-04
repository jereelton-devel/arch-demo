package com.huntercodexs.cinegate.partnersimulator.config.security;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.Assert.assertTrue;

public class ApiKeyInterceptorTest {

    private final ApiKeyInterceptor interceptor = new ApiKeyInterceptor("secret");

    @Test
    public void acceptsTheConfiguredKey() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(ApiKeyInterceptor.HEADER, "secret");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), null));
    }

    @Test(expected = ApiException.class)
    public void rejectsAWrongKey() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(ApiKeyInterceptor.HEADER, "other");
        interceptor.preHandle(request, new MockHttpServletResponse(), null);
    }

    @Test(expected = ApiException.class)
    public void rejectsAMissingKey() {
        interceptor.preHandle(new MockHttpServletRequest(), new MockHttpServletResponse(), null);
    }
}
