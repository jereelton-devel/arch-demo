package com.huntercodexs.archdemo.postalcode.config.archdemo;

import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class AliveServiceTest {

    private static AliveService service() {
        AliveService service = new AliveService();
        service.basicAuthService = "arch-demo:secret";
        return service;
    }

    @Test
    public void aliveWithValidBasicAuth() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Basic " + Base64.getEncoder().encodeToString("arch-demo:secret".getBytes()));
        assertEquals("alive", service().alive(request));
    }

    @Test
    public void nullWithoutAuthorizationHeader() {
        assertNull(service().alive(new MockHttpServletRequest()));
    }

    @Test
    public void nullWithInvalidCredentialsOrEncoding() {
        MockHttpServletRequest wrong = new MockHttpServletRequest();
        wrong.addHeader("Authorization", "Basic " + Base64.getEncoder().encodeToString("x:y".getBytes()));
        assertNull(service().alive(wrong));

        MockHttpServletRequest invalid = new MockHttpServletRequest();
        invalid.addHeader("Authorization", "Basic %%%");
        assertNull(service().alive(invalid));
    }
}
