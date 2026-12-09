package com.huntercodexs.cinegate.partnerintegration.config.correlation;

import org.springframework.boot.web.client.RestTemplateCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Spec 040: the filter runs before the others (security included), so every log line of the request has the id; the
 * customizer adds the interceptor to every RestTemplate built by the RestTemplateBuilder of Spring Boot.
 */
@Configuration
public class CorrelationIdConfig {

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> registration = new FilterRegistrationBean<>(new CorrelationIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return registration;
    }

    @Bean
    public RestTemplateCustomizer correlationIdRestTemplateCustomizer() {
        return restTemplate -> restTemplate.getInterceptors().add(new CorrelationIdInterceptor());
    }
}
