package com.huntercodexs.cinegate.router.config.filter.model;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccessControlRouterEntityTest {

    private static final String INTEGRATION = "/huntercodexs/cinegate/service-partner-integration";

    private static AccessControlRouterEntity accessCode(String allowedRoutes) {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        entity.setAllowedRoutes(allowedRoutes);
        return entity;
    }

    @Test
    public void emptyListAllowsEveryRoute() {
        assertTrue(accessCode(null).allowsPath("/huntercodexs/cinegate/service-users/api/users"));
        assertTrue(accessCode(" ").allowsPath("/huntercodexs/cinegate/service-users/api/users"));
    }

    @Test
    public void prefixMatchesWholePathSegments() {
        AccessControlRouterEntity partner = accessCode(INTEGRATION + "/");
        assertTrue(partner.allowsPath(INTEGRATION + "/api/partners/me"));
        assertFalse(partner.allowsPath("/huntercodexs/cinegate/service-partner-integration-x/api"));
        assertFalse(partner.allowsPath("/huntercodexs/cinegate/service-users/api/users"));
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
