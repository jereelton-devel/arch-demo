package com.huntercodexs.cinegate.partnerintegration.config.web;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.ForwardedHeaderFilter;

/**
 * Spec 039 (R10): requests come through the ROUTER, which sends X-Forwarded-Host/Port/Proto. With this filter the
 * request URL is the one of the ROUTER, so the Swagger UI announces the ROUTER as server (not the address of this
 * instance) and its "Try it out" goes through the ROUTER. Safe because only the ROUTER reaches the services (the
 * services listen only on the local machine, spec 039 R8; NetworkPolicy in a cluster, spec 012).
 */
@Configuration
public class ForwardedHeadersConfig {

    @Bean
    public FilterRegistrationBean<ForwardedHeaderFilter> forwardedHeaderFilter() {
        FilterRegistrationBean<ForwardedHeaderFilter> registration = new FilterRegistrationBean<>(new ForwardedHeaderFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
