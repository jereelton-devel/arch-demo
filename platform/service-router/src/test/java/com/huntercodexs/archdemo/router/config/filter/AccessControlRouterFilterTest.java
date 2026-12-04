package com.huntercodexs.archdemo.router.config.filter;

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
        assertEquals("/huntercodexs/arch-demo/service-postal-code/api/address",
                path("/huntercodexs/arch-demo/service-postal-code/api/address"));
    }

    @Test
    public void normalizedPath_rejectsPathParametersAndEncodedSeparators() {
        assertNull(path("/huntercodexs/arch-demo/service-rules/api/check-rules;x=/api-docs"));
        assertNull(path("/huntercodexs/arch-demo/service-rules/api/check-rules;/arch-demo-status"));
        assertNull(path("/huntercodexs/arch-demo/service-rules/api/check-rules%3B/api-docs"));
        assertNull(path("/huntercodexs/arch-demo/service-rules/api/x%2F..%2Farch-demo-status"));
        assertNull(path("/huntercodexs/arch-demo/service-rules/api/%2e%2e/arch-demo-status"));
    }

    @Test
    public void normalizedPath_rejectsDotSegments() {
        assertNull(path("/huntercodexs/arch-demo/service-rules/api/../x/arch-demo-status"));
    }

    @Test
    public void documentationPaths() {
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/api-docs/service-postal-code"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/api-docs/service-postal-code/swagger-config"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/arch-demo/service-postal-code/swagger-ui"));
        assertTrue(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/arch-demo/service-postal-code/swagger-ui/index.html"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/arch-demo/service-rules/api/check-rules"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/arch-demo/service-postal-code/api/address-api-docs"));
        /*spec 002, B2: swagger-ui only at the service root*/
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/arch-demo/service-users/api/users/swagger-ui"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/huntercodexs/arch-demo/service-order/api/orders/swagger-ui/x"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/x/swagger-ui/index.html"));
        assertFalse(AccessControlRouterFilter.isDocumentationPath("/api-docsx"));
    }
}
