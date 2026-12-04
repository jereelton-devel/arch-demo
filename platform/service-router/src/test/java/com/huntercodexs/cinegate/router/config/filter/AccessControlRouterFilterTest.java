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
        assertEquals("/huntercodexs/cinegate/service-postal-code/api/address",
                path("/huntercodexs/cinegate/service-postal-code/api/address"));
    }

    @Test
    public void normalizedPath_rejectsPathParametersAndEncodedSeparators() {
        assertNull(path("/huntercodexs/cinegate/service-rules/api/check-rules;x=/api-docs"));
        assertNull(path("/huntercodexs/cinegate/service-rules/api/check-rules;/cinegate-status"));
        assertNull(path("/huntercodexs/cinegate/service-rules/api/check-rules%3B/api-docs"));
        assertNull(path("/huntercodexs/cinegate/service-rules/api/x%2F..%2Fcinegate-status"));
        assertNull(path("/huntercodexs/cinegate/service-rules/api/%2e%2e/cinegate-status"));
    }

    @Test
    public void normalizedPath_rejectsDotSegments() {
        assertNull(path("/huntercodexs/cinegate/service-rules/api/../x/cinegate-status"));
    }

    @Test
    public void documentationPaths() {
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/api-docs/service-postal-code"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/api-docs/service-postal-code/swagger-config"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/cinegate/service-postal-code/swagger-ui"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/cinegate/service-postal-code/swagger-ui/index.html"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/cinegate/service-rules/api/check-rules"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/cinegate/service-postal-code/api/address-api-docs"));
        /*spec 002, B2: swagger-ui only at the service root*/
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/cinegate/service-users/api/users/swagger-ui"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/cinegate/service-order/api/orders/swagger-ui/x"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/x/swagger-ui/index.html"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/api-docsx"));
    }
}
