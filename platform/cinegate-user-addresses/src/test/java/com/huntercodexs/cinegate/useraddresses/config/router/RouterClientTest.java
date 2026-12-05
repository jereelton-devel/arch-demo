package com.huntercodexs.cinegate.useraddresses.config.router;

import org.junit.After;
import org.junit.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class RouterClientTest {

    private final RouterClient client =
            new RouterClient(new RestTemplateBuilder(), "http://localhost:33001", "XYZ-123", 1000, 1000);

    @After
    public void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    public void forwardsBearerAndAccessCodeOfCurrentRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer abc");
        request.addHeader("Access-Code", "XYZ-456");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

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
}
