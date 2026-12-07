package com.huntercodexs.cinegate.partnersimulator.config.tenant;

import java.util.Collections;

/** Cinemas of the tests (spec 036): CINE-DEMO (main) and CINE-CENTRO. */
public final class TenantTesting {

    public static final Tenant DEMO = new Tenant("CINE-DEMO", "Cine Demo", "demo-key", "demo-client", "demo-secret",
            "PTN-CINE-DEMO", "demo-webhook-secret");
    public static final Tenant CENTRO = new Tenant("CINE-CENTRO", "Cine Demo Centro", "centro-key", "centro-client",
            "centro-secret", "PTN-CINE-CENTRO", "centro-webhook-secret");

    private TenantTesting() {
    }

    public static Tenants tenants() {
        return new Tenants(DEMO, Collections.singletonList(CENTRO));
    }

    /** Runs the action as a request of this cinema. */
    public static void as(Tenant tenant, Runnable action) {
        TenantContext.set(tenant);
        try {
            action.run();
        } finally {
            TenantContext.clear();
        }
    }
}
