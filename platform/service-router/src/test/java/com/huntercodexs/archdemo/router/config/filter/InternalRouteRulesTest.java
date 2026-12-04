package com.huntercodexs.archdemo.router.config.filter;

import com.huntercodexs.archdemo.router.config.filter.model.AccessControlRouterEntity;
import org.junit.Test;

import static com.huntercodexs.archdemo.router.config.setup.RouterMessagesSetup.SERVICE_INTERNAL_ROUTE_ERROR;
import static com.huntercodexs.archdemo.router.config.setup.RouterMessagesSetup.SERVICE_ROUTE_FORBIDDEN_ERROR;
import static org.junit.Assert.*;

/**
 * Spec 003: /internal/ routes (callbacks between services) are reserved to internal Access-Codes (SYS-INTERNAL).
 */
public class InternalRouteRulesTest {

    private static final String ORDER_API = "/huntercodexs/arch-demo/service-order/api";
    private static final String INTEGRATION = "/huntercodexs/arch-demo/service-partner-integration/";
    private static final String INTERNAL_CALLBACK = ORDER_API + "/internal/orders/1/payment-events";

    private static AccessControlRouterEntity platformCode() {
        return new AccessControlRouterEntity();
    }

    private static AccessControlRouterEntity internalCode() {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        entity.setInternalAccess(true);
        return entity;
    }

    private static AccessControlRouterEntity partnerCode() {
        AccessControlRouterEntity entity = new AccessControlRouterEntity();
        entity.setAllowedRoutes(INTEGRATION);
        entity.setPartnerCode(" CINE-DEMO ");
        return entity;
    }

    @Test
    public void internalPathDetection() {
        assertTrue(AccessControlRouterEntity.isInternalPath(INTERNAL_CALLBACK));
        assertTrue(AccessControlRouterEntity.isInternalPath(ORDER_API + "/internal"));
        assertFalse(AccessControlRouterEntity.isInternalPath(ORDER_API + "/orders/1"));
        assertFalse(AccessControlRouterEntity.isInternalPath(ORDER_API + "/internals/1"));
        assertFalse(AccessControlRouterEntity.isInternalPath(ORDER_API + "/x-internal/1"));
        assertFalse(AccessControlRouterEntity.isInternalPath(null));
    }

    @Test
    public void platformAccessCodeCannotReachInternalRoutes() {
        assertEquals(SERVICE_INTERNAL_ROUTE_ERROR, AccessControlRouterFilter.routeError(platformCode(), INTERNAL_CALLBACK));
        assertEquals(50011, SERVICE_INTERNAL_ROUTE_ERROR.getCode());
        assertEquals(403, SERVICE_INTERNAL_ROUTE_ERROR.getHttpStatus().value());
    }

    @Test
    public void partnerAccessCodeCannotReachInternalRoutesEvenInsideItsPrefix() {
        assertEquals(SERVICE_INTERNAL_ROUTE_ERROR,
                AccessControlRouterFilter.routeError(partnerCode(), INTEGRATION + "api/internal/x"));
    }

    @Test
    public void internalAccessCodeReachesInternalAndRegularRoutes() {
        assertNull(AccessControlRouterFilter.routeError(internalCode(), INTERNAL_CALLBACK));
        assertNull(AccessControlRouterFilter.routeError(internalCode(), ORDER_API + "/orders/1"));
    }

    @Test
    public void allowedRoutesStillApply() {
        assertEquals(SERVICE_ROUTE_FORBIDDEN_ERROR,
                AccessControlRouterFilter.routeError(partnerCode(), ORDER_API + "/orders/1"));
        assertNull(AccessControlRouterFilter.routeError(partnerCode(), INTEGRATION + "api/partners/me"));
        assertNull(AccessControlRouterFilter.routeError(platformCode(), ORDER_API + "/orders/1"));
    }

    @Test
    public void partnerHeaderOnlyForPartnerAccessCodes() {
        assertEquals("CINE-DEMO", AccessControlRouterFilter.partnerCodeFor(partnerCode()));
        assertNull(AccessControlRouterFilter.partnerCodeFor(platformCode()));

        AccessControlRouterEntity internalWithPartner = internalCode();
        internalWithPartner.setPartnerCode("CINE-DEMO");
        assertNull(AccessControlRouterFilter.partnerCodeFor(internalWithPartner));
    }
}
