package com.huntercodexs.cinegate.router.config.filter.model;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccessControlRouterEntityTest {

    private static final String INTEGRATION = "/huntercodexs/api/v1/cinegate/partners";

    private static AccessControlRouterEntity accessCode(String allowedRoutes) {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        entity.setAllowedRoutes(allowedRoutes);
        return entity;
    }

    @Test
    public void emptyListAllowsEveryRoute() {
        assertTrue(accessCode(null).allowsPath("/huntercodexs/api/v1/cinegate/users"));
        assertTrue(accessCode(" ").allowsPath("/huntercodexs/api/v1/cinegate/users"));
    }

    @Test
    public void prefixMatchesWholePathSegments() {
        AccessControlRouterEntity partner = accessCode(INTEGRATION + "/");
        assertTrue(partner.allowsPath(INTEGRATION + "/me"));
        assertFalse(partner.allowsPath("/huntercodexs/api/v1/cinegate/partners-x"));
        assertFalse(partner.allowsPath("/huntercodexs/api/v1/cinegate/users"));
        assertTrue(accessCode(INTEGRATION).allowsPath(INTEGRATION + "/1/showtimes"));
        assertFalse(accessCode(INTEGRATION).allowsPath(INTEGRATION + "2"));
    }

    @Test
    public void severalPrefixes() {
        AccessControlRouterEntity entity = accessCode("/a/b, /c");
        assertTrue(entity.allowsPath("/c/d"));
        assertTrue(entity.allowsPath("/a/b/x"));
        assertFalse(entity.allowsPath("/a/bx"));
    }
}
