package com.huntercodexs.cinegate.discovery.config.security;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.junit4.SpringRunner;

import static org.junit.Assert.assertEquals;

/**
 * Spec 039 (R5) with the real context: after the failures the right password is refused too; other users (the machine
 * user of the services) are not affected (D4). Each test uses its own user, so the order does not matter.
 */
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.security.username=test-user",
        "eureka.security.password=test-password",
        "cinegate.admin.max-failed-attempts=3",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false",
        "spring.zipkin.enabled=false",
        "spring.cloud.config.enabled=false",
        "logging.file=target/test-logs/CINEGATE-DISCOVERY.log"
})
public class LoginLockTest {

    @Autowired
    private TestRestTemplate rest;

    private HttpStatus apps(String user, String password) {
        return rest.withBasicAuth(user, password).getForEntity("/eureka/apps", String.class).getStatusCode();
    }

    @Test
    public void rightPasswordIsRefusedWhileLockedAndOtherUsersKeepWorking() {
        for (int i = 0; i < 3; i++) {
            assertEquals(HttpStatus.UNAUTHORIZED, apps("cinegate-admin", "wrong-" + i));
        }
        assertEquals("locked", HttpStatus.UNAUTHORIZED, apps("cinegate-admin", "cinegate-admin-demo-0001"));
        assertEquals("the machine user of the services is not locked", HttpStatus.OK, apps("test-user", "test-password"));
    }

    @Test
    public void failuresBelowTheLimitDoNotLock() {
        for (int i = 0; i < 2; i++) {
            assertEquals(HttpStatus.UNAUTHORIZED, apps("test-user", "wrong-" + i));
        }
        assertEquals(HttpStatus.OK, apps("test-user", "test-password"));
    }
}
