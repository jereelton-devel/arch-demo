package com.huntercodexs.cinegate.users.account;

import com.huntercodexs.cinegate.users.account.client.AddressClient;
import com.huntercodexs.cinegate.users.account.client.CredentialClient;
import com.huntercodexs.cinegate.users.account.client.MailerClient;
import com.huntercodexs.cinegate.users.account.client.ShortLinkClient;
import com.huntercodexs.cinegate.users.config.error.ApiError;
import com.huntercodexs.cinegate.users.config.error.ApiException;
import com.huntercodexs.cinegate.users.config.router.RouterClient;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/*Every sign-up call uses the internal service account (exchangeInternal), never the app Access-Code*/
public class AccountClientsTest {

    private RouterClient router;

    @Before
    public void setUp() {
        router = mock(RouterClient.class);
    }

    private static HttpClientErrorException clientError(HttpStatus status, String body) {
        return new HttpClientErrorException(status, status.getReasonPhrase(), new HttpHeaders(),
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    private static final String USER = "11111111-1111-4111-8111-111111111111";
    private static final String ADDRESS = "22222222-2222-4222-8222-222222222222";

    private static void assertError(ApiError expected, Runnable call) {
        try {
            call.run();
            fail("expected " + expected);
        } catch (ApiException e) {
            assertEquals(expected.getErrorCode(), e.getErrorCode());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void addressCreatedReturnsItsId() {
        when(router.exchangeInternal(eq(HttpMethod.POST), anyString(), any(), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Collections.singletonMap("id", ADDRESS)));
        assertEquals(ADDRESS, new AddressClient(router).create(USER, "12090-002", "100", null));
        verify(router, never()).exchange(any(), anyString(), any(), any(Class.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void addressErrors() {
        AddressClient client = new AddressClient(router);
        when(router.exchangeInternal(eq(HttpMethod.POST), anyString(), any(), any(Class.class)))
                .thenThrow(clientError(HttpStatus.UNPROCESSABLE_ENTITY, "{\"errorCode\":3003,\"message\":\"x\"}"))
                .thenThrow(clientError(HttpStatus.BAD_REQUEST, "{\"errorCode\":3000,\"message\":\"x\"}"))
                .thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY))
                .thenThrow(clientError(HttpStatus.FORBIDDEN, "{\"code\":50011,\"message\":\"x\"}"))
                .thenThrow(new ResourceAccessException("timeout"));
        assertError(ApiError.ADDRESS_REJECTED, () -> client.create(USER, "00000-000", "1", null));
        assertError(ApiError.ADDRESS_REJECTED, () -> client.create(USER, "00000-000", "1", null));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.create(USER, "00000-000", "1", null));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.create(USER, "00000-000", "1", null));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.create(USER, "00000-000", "1", null));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void addressDeleteIsBestEffort() {
        when(router.exchangeInternal(eq(HttpMethod.DELETE), anyString(), any(), any(Class.class), any()))
                .thenThrow(new ResourceAccessException("down"));
        new AddressClient(router).delete(ADDRESS);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void credentialErrors() {
        CredentialClient client = new CredentialClient(router);
        when(router.exchangeInternal(eq(HttpMethod.POST), anyString(), any(), any(Class.class)))
                .thenThrow(clientError(HttpStatus.CONFLICT, "{\"errorCode\":10001,\"message\":\"x\"}"))
                .thenThrow(new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR))
                .thenThrow(new ResourceAccessException("down"));
        assertError(ApiError.EMAIL_ALREADY_EXISTS, () -> client.create(USER, "a@b.com", "secret123"));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.create(USER, "a@b.com", "secret123"));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.create(USER, "a@b.com", "secret123"));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void credentialActivationAndRemoval() {
        CredentialClient client = new CredentialClient(router);
        when(router.exchangeInternal(eq(HttpMethod.POST), endsWith("/activate"), any(), any(Class.class), eq(USER)))
                .thenThrow(new ResourceAccessException("down"));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.activate(USER));

        when(router.exchangeInternal(eq(HttpMethod.DELETE), anyString(), any(), any(Class.class), eq(USER)))
                .thenThrow(new ResourceAccessException("down"));
        client.delete(USER);
        verify(router).exchangeInternal(eq(HttpMethod.DELETE),
                eq("/huntercodexs/api/v1/cinegate/internal/customers/{userId}"), isNull(),
                eq(Void.class), eq(USER));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void mailerFailureIsReportedNotThrown() {
        when(router.exchangeInternal(eq(HttpMethod.POST), anyString(), any(), any(Class.class)))
                .thenReturn(ResponseEntity.ok("{}"))
                .thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY));
        MailerClient client = new MailerClient(router);
        assertTrue(client.send(USER, "s", "b"));
        assertFalse(client.send(USER, "s", "b"));
    }

    /* ---------- CINEGATE-SHORTENER (spec 041) ---------- */

    @Test
    @SuppressWarnings("unchecked")
    public void shortLinkCreatedWithTheInternalAccount() {
        when(router.exchangeInternal(eq(HttpMethod.POST), eq("/huntercodexs/api/v1/cinegate/internal/short-links"), any(),
                any(Class.class)))
                .thenReturn(new ResponseEntity<>(Collections.singletonMap("shortUrl", "http://localhost:33001/s/Ab3dE6gH9jK2"),
                        HttpStatus.CREATED));
        assertEquals(java.util.Optional.of("http://localhost:33001/s/Ab3dE6gH9jK2"),
                new ShortLinkClient(router, true).shorten("http://app/verify?token=x", java.time.Duration.ofHours(24)));
        org.mockito.ArgumentCaptor<java.util.Map> body = org.mockito.ArgumentCaptor.forClass(java.util.Map.class);
        verify(router).exchangeInternal(eq(HttpMethod.POST), anyString(), body.capture(), any(Class.class));
        assertEquals("http://app/verify?token=x", body.getValue().get("targetUrl"));
        assertEquals(86400L, body.getValue().get("ttlSeconds"));
        verify(router, never()).exchange(any(), anyString(), any(), any(Class.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shortenerFailureGivesNoShortLink() {
        ShortLinkClient client = new ShortLinkClient(router, true);
        when(router.exchangeInternal(any(), anyString(), any(), any(Class.class)))
                .thenThrow(new ResourceAccessException("connection refused"))
                .thenThrow(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE))
                .thenThrow(new IllegalStateException("internal token not available"))
                .thenReturn(ResponseEntity.ok(Collections.emptyMap()));
        for (int i = 0; i < 4; i++) {
            assertFalse(client.shorten("http://app/verify?token=x", java.time.Duration.ofHours(24)).isPresent());
        }
    }

    @Test
    public void shortLinkTurnedOffDoesNotCallTheShortener() {
        assertFalse(new ShortLinkClient(router, false).shorten("http://app/x", java.time.Duration.ofHours(1)).isPresent());
        verifyZeroInteractions(router);
    }

    /* ---------- spec 017 ---------- */

    @Test
    @SuppressWarnings("unchecked")
    public void credentialPasswordAndEmailRoutes() {
        CredentialClient client = new CredentialClient(router);
        client.changePassword(USER, "newSecret456");
        client.checkPassword(USER, "secret123");
        client.changeEmail(USER, "maria.nova@example.com");
        verify(router).exchangeInternal(eq(HttpMethod.PUT), eq("/huntercodexs/api/v1/cinegate/internal/customers/{userId}/password"),
                eq(Collections.singletonMap("password", "newSecret456")), eq(Void.class), eq(USER));
        verify(router).exchangeInternal(eq(HttpMethod.POST), eq("/huntercodexs/api/v1/cinegate/internal/customers/{userId}/password/check"),
                eq(Collections.singletonMap("password", "secret123")), eq(Void.class), eq(USER));
        verify(router).exchangeInternal(eq(HttpMethod.PUT), eq("/huntercodexs/api/v1/cinegate/internal/customers/{userId}/email"),
                eq(Collections.singletonMap("email", "maria.nova@example.com")), eq(String.class), eq(USER));
        verify(router, never()).exchange(any(), anyString(), any(), any(Class.class), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void checkPasswordErrors() {
        CredentialClient client = new CredentialClient(router);
        when(router.exchangeInternal(eq(HttpMethod.POST), anyString(), any(), any(Class.class), any()))
                .thenThrow(clientError(HttpStatus.UNPROCESSABLE_ENTITY, "{\"errorCode\":10003,\"message\":\"x\"}"))
                .thenThrow(clientError(HttpStatus.LOCKED, "{\"errorCode\":10004,\"message\":\"x\"}"))
                .thenThrow(clientError(HttpStatus.NOT_FOUND, "{\"errorCode\":10002,\"message\":\"x\"}"))
                .thenThrow(new ResourceAccessException("timeout"));
        assertError(ApiError.CURRENT_PASSWORD_MISMATCH, () -> client.checkPassword(USER, "wrong"));
        assertError(ApiError.ACCOUNT_LOCKED, () -> client.checkPassword(USER, "wrong"));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.checkPassword(USER, "wrong"));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.checkPassword(USER, "wrong"));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void changeEmailAndPasswordErrors() {
        CredentialClient client = new CredentialClient(router);
        when(router.exchangeInternal(eq(HttpMethod.PUT), anyString(), any(), any(Class.class), any()))
                .thenThrow(clientError(HttpStatus.CONFLICT, "{\"errorCode\":10001,\"message\":\"x\"}"))
                .thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY))
                .thenThrow(new ResourceAccessException("timeout"));
        assertError(ApiError.EMAIL_ALREADY_EXISTS, () -> client.changeEmail(USER, "joao@example.com"));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.changeEmail(USER, "joao@example.com"));
        assertError(ApiError.SIGN_UP_SERVICE_FAILURE, () -> client.changePassword(USER, "newSecret456"));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void mailerToThePendingEmailSendsOnlyTheRecipientKind() {
        MailerClient client = new MailerClient(router);
        assertTrue(client.sendToPendingEmail(USER, "s", "b"));
        assertTrue(client.send(USER, "s", "b"));
        org.mockito.ArgumentCaptor<Object> body = org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(router, times(2)).exchangeInternal(eq(HttpMethod.POST), eq("/huntercodexs/api/v1/cinegate/messages"),
                body.capture(), eq(String.class));
        java.util.Map<String, Object> pending = (java.util.Map<String, Object>) body.getAllValues().get(0);
        java.util.Map<String, Object> account = (java.util.Map<String, Object>) body.getAllValues().get(1);
        assertEquals("PENDING_EMAIL", pending.get("recipient"));
        assertEquals(USER, pending.get("userId"));
        assertFalse(account.containsKey("recipient"));
        when(router.exchangeInternal(any(), anyString(), any(), any(Class.class))).thenThrow(new ResourceAccessException("x"));
        assertFalse(client.sendToPendingEmail(USER, "s", "b"));
    }
}
