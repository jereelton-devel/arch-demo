package com.huntercodexs.archdemo.router.config.filter.model;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Spec 015: route patterns ("*" = one segment, trailing "$" = exact path), anonymous routes and the client of the
 * Access-Code.
 */
public class AccessControlRouterEntityPatternsTest {

    private static final String PARTNERS = "/huntercodexs/arch-demo/service-partner-integration/api/partners";
    private static final String ACCOUNTS = "/huntercodexs/arch-demo/service-users/api/accounts";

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
        entity.setBasicAuth("YXJjaF9kZW1vX2N1c3RvbWVyX2FwcDoxMTExMTExMS0yMjIyLTMzMzMtNDQ0NC05OTk5OTk5OTk5OTk=");
        assertEquals("arch_demo_customer_app", entity.clientId());
        entity.setBasicAuth("Basic YXJjaF9kZW1vX2NsaWVudF8xOjExMTExMTExLTIyMjItMzMzMy00NDQ0LTU1NTU1NTU1NTU1NQ==");
        assertEquals("arch_demo_client_1", entity.clientId());
        entity.setBasicAuth("not base64 !");
        assertNull(entity.clientId());
        entity.setBasicAuth("bm9zZXBhcmF0b3I=");
        assertNull(entity.clientId());
    }
}
