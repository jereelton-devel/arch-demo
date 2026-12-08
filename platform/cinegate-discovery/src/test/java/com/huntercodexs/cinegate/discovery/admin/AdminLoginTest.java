package com.huntercodexs.cinegate.discovery.admin;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Spec 038: the browser logs in to the Spring Boot Admin with the form of the Admin (session) and the logout ends it;
 * machines keep using HTTP basic. Redirects follow the X-Forwarded-* headers of the ROUTER. Redirects are not followed
 * by the TestRestTemplate (Apache HttpClient), so each step is checked.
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
public class AdminLoginTest {

    @Autowired
    private TestRestTemplate rest;

    private ResponseEntity<String> browserGet(String path, String cookie, HttpHeaders extra) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(Collections.singletonList(MediaType.TEXT_HTML));
        if (cookie != null) {
            headers.add(HttpHeaders.COOKIE, cookie);
        }
        if (extra != null) {
            headers.putAll(extra);
        }
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    private ResponseEntity<String> login(String username, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("username", username);
        form.add("password", password);
        return rest.postForEntity("/admin/login", new HttpEntity<>(form, headers), String.class);
    }

    private static String sessionCookie(ResponseEntity<?> response) {
        String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertNotNull("session cookie", setCookie);
        return setCookie.split(";")[0];
    }

    private static String location(ResponseEntity<?> response) {
        return response.getHeaders().getLocation().toString();
    }

    @Test
    public void browserWithoutSessionGoesToTheLoginPageOfTheAdmin() {
        ResponseEntity<String> response = browserGet("/admin", null, null);
        assertEquals(HttpStatus.FOUND, response.getStatusCode());
        assertTrue(location(response), location(response).endsWith("/admin/login"));
        assertNull("no basic dialog for the browser", response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    public void loginPageAndAssetsAreOpen() {
        ResponseEntity<String> page = browserGet("/admin/login", null, null);
        assertEquals(HttpStatus.OK, page.getStatusCode());
        assertTrue(page.getBody(), page.getBody().contains("name=\"username\""));
        assertEquals(HttpStatus.OK, browserGet("/admin/assets/css/sba-core.css", null, null).getStatusCode());
    }

    @Test
    public void wrongPasswordGoesBackToTheLoginWithError() {
        ResponseEntity<String> response = login("test-user", "wrong");
        assertEquals(HttpStatus.FOUND, response.getStatusCode());
        assertTrue(location(response), location(response).endsWith("/admin/login?error"));
    }

    @Test
    public void loginOpensTheAdminAndLogoutReallyEndsTheSession() {
        ResponseEntity<String> logged = login("test-user", "test-password");
        assertEquals(HttpStatus.FOUND, logged.getStatusCode());
        assertTrue(location(logged), location(logged).endsWith("/admin/"));
        String cookie = sessionCookie(logged);

        assertEquals(HttpStatus.OK, browserGet("/admin/", cookie, null).getStatusCode());

        /*the logout form of the Admin UI: POST logout (relative to /admin/)*/
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.COOKIE, cookie);
        ResponseEntity<String> logout = rest.exchange("/admin/logout", HttpMethod.POST, new HttpEntity<>(headers), String.class);
        assertEquals(HttpStatus.FOUND, logout.getStatusCode());
        assertTrue(location(logout), location(logout).endsWith("/admin/login?logout"));

        ResponseEntity<String> after = browserGet("/admin/", cookie, null);
        assertEquals("the old session no longer opens the Admin", HttpStatus.FOUND, after.getStatusCode());
        assertTrue(location(after), location(after).endsWith("/admin/login"));
    }

    @Test
    public void redirectsThroughTheRouterStayOnTheRouter() {
        HttpHeaders forwarded = new HttpHeaders();
        forwarded.add("X-Forwarded-Host", "router.test:33001");
        forwarded.add("X-Forwarded-Port", "33001");
        forwarded.add("X-Forwarded-Proto", "http");
        ResponseEntity<String> response = browserGet("/admin", null, forwarded);
        assertEquals(HttpStatus.FOUND, response.getStatusCode());
        assertEquals("http://router.test:33001/admin/login", location(response));
    }

    @Test
    public void machinesKeepUsingBasic() {
        ResponseEntity<String> withoutCredential = rest.getForEntity("/eureka/apps", String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, withoutCredential.getStatusCode());
        assertNotNull(withoutCredential.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE));
        assertEquals(HttpStatus.OK, rest.withBasicAuth("test-user", "test-password")
                .getForEntity("/eureka/apps", String.class).getStatusCode());
    }

    @Test
    public void xhrOfTheAdminUiGets401WithoutTheBrowserDialog() {
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-Requested-With", "XMLHttpRequest");
        ResponseEntity<String> response = rest.exchange("/admin/applications", HttpMethod.GET, new HttpEntity<>(headers), String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNull(response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE));
    }
}
