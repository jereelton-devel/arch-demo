package com.huntercodexs.cinegate.discovery.admin;

import com.netflix.appinfo.InstanceInfo;
import de.codecentric.boot.admin.server.domain.values.Registration;
import org.junit.Test;
import org.springframework.cloud.netflix.eureka.EurekaDiscoveryClient.EurekaServiceInstance;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Spec 038, R10: the application link in the Admin opens the Swagger UI through the router (the instance root has
 * no mapping, 404); the health and management URLs keep pointing to the instance.
 */
public class DocumentationLinkServiceInstanceConverterTest {

    private static final String DOCS =
            "http://localhost:33001/huntercodexs/api/v1/cinegate/docs/{service}/swagger-ui/index.html";

    private final DocumentationLinkServiceInstanceConverter converter = new DocumentationLinkServiceInstanceConverter(
            DOCS, Arrays.asList("CINEGATE-USERS", " cinegate-order ", ""));

    private static EurekaServiceInstance instance(String name) {
        InstanceInfo info = InstanceInfo.Builder.newBuilder()
                .setAppName(name)
                .setInstanceId(name + ":1")
                .setHostName("10.0.0.5")
                .setIPAddr("10.0.0.5")
                .setPort(43677)
                .setHomePageUrl(null, "http://10.0.0.5:43677/")
                .setHealthCheckUrls(null, "http://10.0.0.5:43677/actuator/health", null)
                .build();
        return new EurekaServiceInstance(info);
    }

    @Test
    public void documentedServiceLinksToTheSwaggerUiThroughTheRouter() {
        Registration registration = converter.convert(instance("CINEGATE-USERS"));

        assertEquals("http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-users/swagger-ui/index.html",
                registration.getServiceUrl());
        assertEquals("http://10.0.0.5:43677/actuator/health", registration.getHealthUrl());
        assertEquals("http://10.0.0.5:43677/actuator", registration.getManagementUrl());
    }

    @Test
    public void serviceNamesAreMatchedIgnoringCaseAndBlanks() {
        assertEquals("http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-order/swagger-ui/index.html",
                converter.convert(instance("CINEGATE-ORDER")).getServiceUrl());
    }

    @Test
    public void serviceWithoutDocumentationHasNoServiceUrl() {
        Registration registration = converter.convert(instance("CINEGATE-RULES"));

        assertNull(registration.getServiceUrl());
        assertEquals("http://10.0.0.5:43677/actuator/health", registration.getHealthUrl());
        assertEquals("http://10.0.0.5:43677/actuator", registration.getManagementUrl());
    }
}
