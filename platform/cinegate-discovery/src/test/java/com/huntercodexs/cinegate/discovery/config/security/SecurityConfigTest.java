package com.huntercodexs.cinegate.discovery.config.security;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit4.SpringRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Spec 002 (R5): the Eureka Server only answers with the basic auth of eureka.security.login (the same credential
 * every service uses in eureka.client.service-url.defaultZone and the ROUTER uses in the service status check).
 * Only the context of the discovery is started (random port, no registration in itself, no Zipkin).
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
public class SecurityConfigTest {

    private static final String APPS = "/eureka/apps";

    @Autowired
    private TestRestTemplate rest;

    @Test
    public void withoutCredentialIsUnauthorized() {
        assertEquals(HttpStatus.UNAUTHORIZED, rest.getForEntity(APPS, String.class).getStatusCode());
    }

    @Test
    public void wrongPasswordIsUnauthorized() {
        assertEquals(HttpStatus.UNAUTHORIZED,
                rest.withBasicAuth("test-user", "wrong").getForEntity(APPS, String.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED,
                rest.withBasicAuth("other", "test-password").getForEntity(APPS, String.class).getStatusCode());
    }

    @Test
    public void eurekaCredentialListsTheApplications() {
        ResponseEntity<String> response = rest.withBasicAuth("test-user", "test-password")
                .getForEntity(APPS, String.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody(), response.getBody().contains("applications"));
    }

    @Test
    public void actuatorIsProtectedToo() {
        assertEquals(HttpStatus.UNAUTHORIZED, rest.getForEntity("/actuator/health", String.class).getStatusCode());
        assertEquals(HttpStatus.OK, rest.withBasicAuth("test-user", "test-password")
                .getForEntity("/actuator/health", String.class).getStatusCode());
    }
}
