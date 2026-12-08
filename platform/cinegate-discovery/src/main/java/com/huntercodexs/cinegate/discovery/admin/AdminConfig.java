package com.huntercodexs.cinegate.discovery.admin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

/**
 * Replaces the default Eureka converter of the Spring Boot Admin (spec 038, R10): same health and management URLs,
 * but the application link opens the service documentation through the router instead of the instance root.
 */
@Configuration
public class AdminConfig {

    @Bean
    @ConfigurationProperties(prefix = "spring.boot.admin.discovery.converter")
    public DocumentationLinkServiceInstanceConverter serviceInstanceConverter(
            @Value("${cinegate.admin.documentation-url}") String documentationUrl,
            @Value("${cinegate.admin.documented-services}") String documentedServices) {
        /*Split here: in Boot 2.0 @Value does not convert a comma-separated value into a List*/
        return new DocumentationLinkServiceInstanceConverter(documentationUrl,
                Arrays.asList(documentedServices.split(",")));
    }
}
