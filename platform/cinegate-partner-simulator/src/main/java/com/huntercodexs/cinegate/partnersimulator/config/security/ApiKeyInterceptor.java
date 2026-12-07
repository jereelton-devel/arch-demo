package com.huntercodexs.cinegate.partnersimulator.config.security;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenant;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Collections;

/**
 * The simulated partner only answers callers that present its API key (header X-Api-Key), like a real partner system.
 * Spec 036: the key also tells which cinema (tenant) is called; the request only sees the records of that cinema.
 */
@Component
public class ApiKeyInterceptor extends HandlerInterceptorAdapter {

    static final String HEADER = "X-Api-Key";

    private final Tenants tenants;

    @Autowired
    public ApiKeyInterceptor(Tenants tenants) {
        this.tenants = tenants;
    }

    /** Single cinema (CINE-DEMO) with this key, for the tests. */
    public ApiKeyInterceptor(String apiKey) {
        this(new Tenants(new Tenant("CINE-DEMO", "Cine Demo", apiKey, null, null, null, null),
                Collections.emptyList()));
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        TenantContext.set(tenants.byApiKey(request.getHeader(HEADER))
                .orElseThrow(() -> new ApiException(ApiError.UNAUTHORIZED)));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        TenantContext.clear();
    }
}
