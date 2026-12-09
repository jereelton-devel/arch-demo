package com.huntercodexs.cinegate.discovery.admin;

import org.junit.Test;
import org.junit.runner.RunWith;
import de.codecentric.boot.admin.server.cloud.discovery.ServiceInstanceConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit4.SpringRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Spec 038: the Spring Boot Admin runs inside the Eureka Server under /admin (spring-boot-admin-demo design), without
 * changing the Eureka itself. Spec 039: only the human user of the operator opens it; the machine user gets 403.
 */
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.security.username=test-user",
        "eureka.security.password=test-password",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false",
        "spring.zipkin.enabled=false",
        "spring.cloud.config.enabled=false",
        "logging.file=target/test-logs/CINEGATE-DISCOVERY.log"
})
public class AdminServerTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ServiceInstanceConverter converter;

    /*demo operator of application.properties (cinegate.admin.*)*/
    private TestRestTemplate logged() {
        return rest.withBasicAuth("cinegate-admin", "cinegate-admin-demo-0001");
    }

    private TestRestTemplate machine() {
        return rest.withBasicAuth("test-user", "test-password");
    }

    @Test
    public void adminWithoutCredentialIsUnauthorized() {
        assertEquals(HttpStatus.UNAUTHORIZED, rest.getForEntity("/admin", String.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, rest.getForEntity("/admin/applications", String.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, rest.withBasicAuth("cinegate-admin", "wrong")
                .getForEntity("/admin", String.class).getStatusCode());
    }

    @Test
    public void machineUserDoesNotOpenTheAdminNorTheEurekaDashboard() {
        assertEquals(HttpStatus.FORBIDDEN, machine().getForEntity("/admin", String.class).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, machine().getForEntity("/admin/applications", String.class).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, machine().getForEntity("/", String.class).getStatusCode());
        assertEquals(HttpStatus.OK, machine().getForEntity("/eureka/apps", String.class).getStatusCode());
        assertEquals(HttpStatus.OK, machine().getForEntity("/actuator/health", String.class).getStatusCode());
    }

    @Test
    public void adminUiIsServedWithTheEurekaCredential() {
        ResponseEntity<String> response = logged().getForEntity("/admin", String.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getHeaders().getContentType().isCompatibleWith(MediaType.TEXT_HTML));
        assertTrue(response.getBody(), response.getBody().contains("Spring Boot Admin"));
    }

    @Test
    public void adminUiUsesARelativeBaseSoItWorksThroughTheRouter() {
        String body = logged().getForEntity("/admin", String.class).getBody();
        assertTrue(body, body.contains("<base href=\"/admin/\">"));
    }

    @Test
    public void adminApiListsTheApplications() {
        ResponseEntity<String> response = logged().getForEntity("/admin/applications", String.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody(), response.getBody().startsWith("["));
    }

    @Test
    public void eurekaKeepsWorkingNextToTheAdmin() {
        assertEquals(HttpStatus.OK, machine().getForEntity("/eureka/apps", String.class).getStatusCode());
        assertEquals(HttpStatus.OK, logged().getForEntity("/eureka/apps", String.class).getStatusCode());
        ResponseEntity<String> dashboard = logged().getForEntity("/", String.class);
        assertEquals(HttpStatus.OK, dashboard.getStatusCode());
        assertTrue(dashboard.getBody().contains("Eureka"));
    }

    @Test
    public void applicationLinksUseTheDocumentationConverter() {
        assertTrue(converter instanceof DocumentationLinkServiceInstanceConverter);
        assertEquals("http://localhost:33001/huntercodexs/api/v1/cinegate/docs/cinegate-users/swagger-ui/index.html",
                ((DocumentationLinkServiceInstanceConverter) converter).serviceUrlOf("CINEGATE-USERS"));
    }
}
