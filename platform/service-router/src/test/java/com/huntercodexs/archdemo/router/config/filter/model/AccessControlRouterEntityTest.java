package com.huntercodexs.archdemo.router.config.filter.model;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccessControlRouterEntityTest {

    private static final String INTEGRATION = "/huntercodexs/arch-demo/service-partner-integration";

    private static AccessControlRouterEntity accessCode(String allowedRoutes) {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        entity.setAllowedRoutes(allowedRoutes);
        return entity;
    }

    @Test
    public void emptyListAllowsEveryRoute() {
        assertTrue(accessCode(null).allowsPath("/huntercodexs/arch-demo/service-users/api/users"));
        assertTrue(accessCode(" ").allowsPath("/huntercodexs/arch-demo/service-users/api/users"));
    }

    @Test
    public void prefixMatchesWholePathSegments() {
        AccessControlRouterEntity partner = accessCode(INTEGRATION + "/");
        assertTrue(partner.allowsPath(INTEGRATION + "/api/partners/me"));
        assertFalse(partner.allowsPath("/huntercodexs/arch-demo/service-partner-integration-x/api"));
        assertFalse(partner.allowsPath("/huntercodexs/arch-demo/service-users/api/users"));
        assertTrue(accessCode(INTEGRATION).allowsPath(INTEGRATION + "/api/partners"));
        assertFalse(accessCode(INTEGRATION).allowsPath(INTEGRATION + "2/api"));
    }

    @Test
    public void severalPrefixes() {
        AccessControlRouterEntity entity = accessCode("/a/b, /c");
        assertTrue(entity.allowsPath("/c/d"));
        assertTrue(entity.allowsPath("/a/b/x"));
        assertFalse(entity.allowsPath("/a/bx"));
    }
}
