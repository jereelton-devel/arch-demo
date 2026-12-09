package com.huntercodexs.cinegate.router.config.tracing;

import brave.sampler.Sampler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.huntercodexs.cinegate.router.config.correlation.CorrelationIdInterceptor;
import org.springframework.web.client.RestTemplate;

@Configuration
public class ZipkinConfig {

    /*status check and check_token of the AccessControlRouterFilter: they carry the correlation id (spec 040)*/
    @Bean
    public RestTemplate getRestTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.getInterceptors().add(new CorrelationIdInterceptor());
        return restTemplate;
    }

    @Bean
    public Sampler alwaysSampler() {
        return Sampler.ALWAYS_SAMPLE;
    }
}
