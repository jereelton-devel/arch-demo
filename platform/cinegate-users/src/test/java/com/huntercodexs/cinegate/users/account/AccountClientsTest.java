package com.huntercodexs.cinegate.users.account;

import com.huntercodexs.cinegate.users.account.client.AddressClient;
import com.huntercodexs.cinegate.users.account.client.CredentialClient;
import com.huntercodexs.cinegate.users.account.client.MailerClient;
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
}
