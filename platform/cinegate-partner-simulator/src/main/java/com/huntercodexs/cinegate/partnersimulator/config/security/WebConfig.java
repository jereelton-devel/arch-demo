package com.huntercodexs.cinegate.partnersimulator.config.security;

import com.huntercodexs.cinegate.partnersimulator.demo.FaultInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    ApiKeyInterceptor apiKeyInterceptor;

    @Autowired
    FaultInterceptor faultInterceptor;

    @Value("${api.prefix}")
    String apiPrefix;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(apiKeyInterceptor).addPathPatterns(apiPrefix + "/**");
        /*after the API key: injected faults of the demo controls (spec 022)*/
        registry.addInterceptor(faultInterceptor).addPathPatterns(apiPrefix + "/**");
    }
}
