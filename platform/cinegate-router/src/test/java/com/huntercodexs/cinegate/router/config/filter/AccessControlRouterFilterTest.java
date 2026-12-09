package com.huntercodexs.cinegate.router.config.filter;

import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.Assert.*;

public class AccessControlRouterFilterTest {

    private static String path(String rawUri) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", rawUri);
        return AccessControlRouterFilter.normalizedPath(request);
    }

    @Test
    public void normalizedPath_keepsRegularPaths() {
        assertEquals("/huntercodexs/api/v1/cinegate/address",
                path("/huntercodexs/api/v1/cinegate/address"));
    }

    @Test
    public void normalizedPath_rejectsPathParametersAndEncodedSeparators() {
        assertNull(path("/huntercodexs/api/v1/cinegate/check-rules;x=/api-docs"));
        assertNull(path("/huntercodexs/api/v1/cinegate/check-rules;/cinegate-status"));
        assertNull(path("/huntercodexs/api/v1/cinegate/check-rules%3B/api-docs"));
        assertNull(path("/huntercodexs/api/v1/cinegate/x%2F..%2Fcinegate-status"));
        assertNull(path("/huntercodexs/api/v1/cinegate/%2e%2e/cinegate-status"));
    }

    @Test
    public void normalizedPath_rejectsDotSegments() {
        assertNull(path("/huntercodexs/api/v1/cinegate/../x/cinegate-status"));
    }

    @Test
    public void documentationPaths() {
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/api-docs/cinegate-postal-code"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/api-docs/cinegate-postal-code/swagger-config"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/api/v1/cinegate/docs/cinegate-postal-code/swagger-ui"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/api/v1/cinegate/docs/cinegate-postal-code/swagger-ui/index.html"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/api/v1/cinegate/check-rules"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/api/v1/cinegate/address-api-docs"));
        /*spec 002, B2: swagger-ui only at the service root*/
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/api/v1/cinegate/users/swagger-ui"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/api/v1/cinegate/orders/swagger-ui/x"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/x/swagger-ui/index.html"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/api-docsx"));
    }

    /*Spec 038: Spring Boot Admin of the discovery*/
    @Test
    public void shortLinkPaths() {
        assertTrue(AccessControlRouterFilter.isShortLinkPath("/s/Ab3dE6gH9jK2"));
        assertTrue(AccessControlRouterFilter.isShortLinkPath("/s/"));
        assertFalse(AccessControlRouterFilter.isShortLinkPath("/s"));
        assertFalse(AccessControlRouterFilter.isShortLinkPath("/short/Ab3dE6gH9jK2"));
        assertFalse(AccessControlRouterFilter.isShortLinkPath("/x/s/Ab3dE6gH9jK2"));
        assertFalse(AccessControlRouterFilter.isShortLinkPath("/huntercodexs/api/v1/cinegate/s/Ab3dE6gH9jK2"));
        assertFalse(AccessControlRouterFilter.isShortLinkPath(null));
    }

    @Test
    public void adminPaths() {
        assertTrue(AccessControlRouterFilter.isAdminPath("/admin"));
        assertTrue(AccessControlRouterFilter.isAdminPath("/admin/"));
        assertTrue(AccessControlRouterFilter.isAdminPath("/admin/applications"));
        assertTrue(AccessControlRouterFilter.isAdminPath("/admin/assets/js/sba-core.js"));
        assertFalse(AccessControlRouterFilter.isAdminPath("/administrator"));
        assertFalse(AccessControlRouterFilter.isAdminPath("/x/admin"));
        assertFalse(AccessControlRouterFilter.isAdminPath("/huntercodexs/api/v1/cinegate/admin"));
        assertFalse(AccessControlRouterFilter.isAdminPath(null));
    }
}
