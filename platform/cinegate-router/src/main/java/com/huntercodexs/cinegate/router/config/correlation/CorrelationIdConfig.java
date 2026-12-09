package com.huntercodexs.cinegate.router.config.correlation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Spec 040: the edge filter runs first of all (before the CORS filter), so every response of the ROUTER has the id;
 * the customizer adds the interceptor to the RestTemplates built by the RestTemplateBuilder.
 */
@Configuration
public class CorrelationIdConfig {

    @Bean
    public FilterRegistrationBean<CorrelationIdEdgeFilter> correlationIdEdgeFilter(
            @Value("${router.access-log.enabled:true}") boolean accessLogEnabled) {
        FilterRegistrationBean<CorrelationIdEdgeFilter> registration =
                new FilterRegistrationBean<>(new CorrelationIdEdgeFilter(accessLogEnabled));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        return registration;
    }

    @Bean
    public RestTemplateCustomizer correlationIdRestTemplateCustomizer() {
        return restTemplate -> restTemplate.getInterceptors().add(new CorrelationIdInterceptor());
    }
}
