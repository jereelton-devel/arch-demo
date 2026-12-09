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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Spec 038: the browser logs in to the Spring Boot Admin with the form of the Admin (session) and the logout ends it;
 * machines keep using HTTP basic. Redirects follow the X-Forwarded-* headers of the ROUTER. Spec 039: the human user
 * of the operator logs in, and the login and logout forms need the CSRF token (XSRF-TOKEN cookie + field _csrf).
 * Redirects and cookies are not handled by the TestRestTemplate, so each step is checked and the cookies are carried.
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

    private static final String ADMIN = "cinegate-admin";
    private static final String ADMIN_PASSWORD = "cinegate-admin-demo-0001";

    /*cookies of a browser: name -> value, updated by each Set-Cookie*/
    private static void keep(Map<String, String> cookies, ResponseEntity<?> response) {
        List<String> setCookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
        if (setCookies == null) {
            return;
        }
        for (String setCookie : setCookies) {
            String[] pair = setCookie.split(";")[0].split("=", 2);
            if (pair.length == 2 && !pair[1].isEmpty()) {
                cookies.put(pair[0], pair[1]);
            } else {
                cookies.remove(pair[0]);
            }
        }
    }

    private static String header(Map<String, String> cookies) {
        return cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("; "));
    }

    /*opens the login page (CSRF cookie) like the browser does before posting the form*/
    private Map<String, String> openLoginPage() {
        Map<String, String> cookies = new LinkedHashMap<>();
        ResponseEntity<String> page = browserGet("/admin/login", null, null);
        assertEquals(HttpStatus.OK, page.getStatusCode());
        keep(cookies, page);
        assertNotNull("CSRF cookie", cookies.get("XSRF-TOKEN"));
        assertTrue("CSRF field in the form", page.getBody().contains("name=\"_csrf\""));
        return cookies;
    }

    private ResponseEntity<String> post(String path, Map<String, String> cookies, MultiValueMap<String, String> form,
                                        boolean withToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.add(HttpHeaders.COOKIE, header(cookies));
        if (withToken) {
            form.add("_csrf", cookies.get("XSRF-TOKEN"));
        }
        ResponseEntity<String> response = rest.postForEntity(path, new HttpEntity<>(form, headers), String.class);
        keep(cookies, response);
        return response;
    }

    private ResponseEntity<String> login(Map<String, String> cookies, String username, String password, boolean withToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("username", username);
        form.add("password", password);
        return post("/admin/login", cookies, form, withToken);
    }

    private ResponseEntity<String> login(String username, String password) {
        return login(openLoginPage(), username, password, true);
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
        Map<String, String> cookies = openLoginPage();
        ResponseEntity<String> logged = login(cookies, ADMIN, ADMIN_PASSWORD, true);
        assertEquals(HttpStatus.FOUND, logged.getStatusCode());
        assertTrue(location(logged), location(logged).endsWith("/admin/"));
        String cookie = header(cookies);

        ResponseEntity<String> panel = browserGet("/admin/", cookie, null);
        assertEquals(HttpStatus.OK, panel.getStatusCode());
        /*the Admin UI builds its logout form with the token of the XSRF-TOKEN cookie and the parameter name given here*/
        assertTrue("CSRF settings for the Admin UI", panel.getBody().contains("parameterName: \"_csrf\""));

        /*the logout form of the Admin UI: POST logout (relative to /admin/) with the token*/
        ResponseEntity<String> logout = post("/admin/logout", cookies, new LinkedMultiValueMap<>(), true);
        assertEquals(HttpStatus.FOUND, logout.getStatusCode());
        assertTrue(location(logout), location(logout).endsWith("/admin/login?logout"));

        ResponseEntity<String> after = browserGet("/admin/", cookie, null);
        assertEquals("the old session no longer opens the Admin", HttpStatus.FOUND, after.getStatusCode());
        assertTrue(location(after), location(after).endsWith("/admin/login"));
    }

    @Test
    public void loginWithoutTheCsrfTokenIsRefused() {
        ResponseEntity<String> response = login(openLoginPage(), ADMIN, ADMIN_PASSWORD, false);
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    public void logoutWithoutTheCsrfTokenDoesNotEndTheSession() {
        Map<String, String> cookies = openLoginPage();
        assertEquals(HttpStatus.FOUND, login(cookies, ADMIN, ADMIN_PASSWORD, true).getStatusCode());
        String cookie = header(cookies);

        ResponseEntity<String> logout = post("/admin/logout", cookies, new LinkedMultiValueMap<>(), false);
        assertEquals(HttpStatus.FORBIDDEN, logout.getStatusCode());
        assertEquals("a forged logout keeps the session", HttpStatus.OK, browserGet("/admin/", cookie, null).getStatusCode());
    }

    @Test
    public void machineUserInTheLoginFormGoesBackToTheLoginWithoutSession() {
        Map<String, String> cookies = openLoginPage();
        ResponseEntity<String> response = login(cookies, "test-user", "test-password", true);
        assertEquals(HttpStatus.FOUND, response.getStatusCode());
        assertTrue(location(response), location(response).endsWith("/admin/login?error"));
        ResponseEntity<String> admin = browserGet("/admin/", header(cookies), null);
        assertEquals("no session: back to the login", HttpStatus.FOUND, admin.getStatusCode());
        assertTrue(location(admin), location(admin).endsWith("/admin/login"));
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
        /*the Eureka clients register and renew with POST/PUT without any CSRF token*/
        HttpHeaders json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> renew = rest.withBasicAuth("test-user", "test-password").exchange(
                "/eureka/apps/UNKNOWN-APP/unknown-instance", HttpMethod.PUT, new HttpEntity<>(json), String.class);
        assertEquals("reaches the Eureka (unknown instance), not refused by CSRF", HttpStatus.NOT_FOUND, renew.getStatusCode());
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
