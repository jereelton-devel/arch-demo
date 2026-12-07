package com.huntercodexs.cinegate.partnersimulator.config.tenant;

/**
 * Cinema of the current request (spec 036), set by the X-Api-Key check. Jobs and the public checkout run without a
 * tenant: then nothing is filtered (all cinemas).
 */
public final class TenantContext {

    private static final ThreadLocal<Tenant> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(Tenant tenant) {
        CURRENT.set(tenant);
    }

    /** The tenant of the request, or null outside an authenticated request. */
    public static Tenant current() {
        return CURRENT.get();
    }

    public static String code() {
        Tenant tenant = CURRENT.get();
        return tenant == null ? null : tenant.getCode();
    }

    /** True when the record of this cinema may be seen in the current request. */
    public static boolean allows(String tenantCode) {
        String current = code();
        return current == null || current.equals(tenantCode);
    }

    public static void clear() {
        CURRENT.remove();
    }
}
