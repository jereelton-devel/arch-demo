package com.huntercodexs.cinegate.router.config.filter.model;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Spec 015: route patterns ("*" = one segment, trailing "$" = exact path), anonymous routes and the client of the
 * Access-Code.
 */
public class AccessControlRouterEntityPatternsTest {

    private static final String PARTNERS = "/huntercodexs/cinegate/service-partner-integration/api/partners";
    private static final String ACCOUNTS = "/huntercodexs/cinegate/service-users/api/accounts";

    @Test
    public void exactPattern() {
        assertTrue(AccessControlRouterEntity.matchesAny(PARTNERS + "$", PARTNERS));
        assertTrue(AccessControlRouterEntity.matchesAny(PARTNERS + "$", PARTNERS + "/"));
        assertFalse(AccessControlRouterEntity.matchesAny(PARTNERS + "$", PARTNERS + "/me"));
        assertFalse(AccessControlRouterEntity.matchesAny(PARTNERS + "$", PARTNERS + "/1/reservations/R-1/release"));
    }

    @Test
    public void singleSegmentWildcard() {
        String showtimes = PARTNERS + "/*/showtimes";
        assertTrue(AccessControlRouterEntity.matchesAny(showtimes, PARTNERS + "/1/showtimes"));
        assertTrue(AccessControlRouterEntity.matchesAny(showtimes, PARTNERS + "/1/showtimes/ST-1"));
        assertFalse(AccessControlRouterEntity.matchesAny(showtimes, PARTNERS + "/1/reservations"));
        assertFalse(AccessControlRouterEntity.matchesAny(showtimes, PARTNERS + "/1/2/showtimes"));
        assertFalse(AccessControlRouterEntity.matchesAny(showtimes, PARTNERS + "/showtimes"));
    }

    @Test
    public void prefixesStillMatchWholeSegments() {
        assertTrue(AccessControlRouterEntity.matchesAny(ACCOUNTS + "/verification", ACCOUNTS + "/verification/resend"));
        assertFalse(AccessControlRouterEntity.matchesAny(ACCOUNTS + "/sign-up", ACCOUNTS + "/sign-up-x"));
        assertFalse(AccessControlRouterEntity.matchesAny(ACCOUNTS + "/sign-up", ACCOUNTS + "/me"));
        assertFalse(AccessControlRouterEntity.matchesAny(null, ACCOUNTS));
        assertFalse(AccessControlRouterEntity.matchesAny(" , ", ACCOUNTS));
    }

    @Test
    public void anonymousRoutesAreEmptyByDefault() {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        assertFalse(entity.allowsAnonymousPath(ACCOUNTS + "/sign-up"));
        entity.setAnonymousRoutes(ACCOUNTS + "/sign-up, " + ACCOUNTS + "/terms");
        assertTrue(entity.allowsAnonymousPath(ACCOUNTS + "/terms"));
        assertFalse(entity.allowsAnonymousPath(ACCOUNTS + "/me"));
    }

    @Test
    public void clientIdComesFromTheBasicCredential() {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        assertNull(entity.clientId());
        entity.setBasicAuth("Y2luZWdhdGVfY3VzdG9tZXJfYXBwOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTk5OTk5OTk5OTk5OQ==");
        assertEquals("cinegate_customer_app", entity.clientId());
        entity.setBasicAuth("Basic Y2luZWdhdGVfY2xpZW50XzE6MTExMTExMTEtMjIyMi0zMzMzLTQ0NDQtNTU1NTU1NTU1NTU1");
        assertEquals("cinegate_client_1", entity.clientId());
        entity.setBasicAuth("not base64 !");
        assertNull(entity.clientId());
        entity.setBasicAuth("bm9zZXBhcmF0b3I=");
        assertNull(entity.clientId());
    }
}
