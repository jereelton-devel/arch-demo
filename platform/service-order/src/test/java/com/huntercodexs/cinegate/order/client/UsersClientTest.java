package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.UserId;
import com.huntercodexs.cinegate.order.dto.sales.InvoiceBuyerCallDto;
import com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto;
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
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Spec 016: masked summary of the user and the invoice identity (internal route, internal account). */
public class UsersClientTest {

    private UsersClient client;
    private RouterClient routerClient;

    @Before
    public void setUp() {
        routerClient = mock(RouterClient.class);
        client = new UsersClient();
        client.routerClient = routerClient;
    }

    private static HttpClientErrorException error(HttpStatus status, int errorCode) {
        String body = "{\"errorCode\":" + errorCode + ",\"message\":\"m\"}";
        return new HttpClientErrorException(status, status.getReasonPhrase(), new HttpHeaders(),
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    private void identityAnswers(RuntimeException error) {
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(UsersClient.INVOICE_IDENTITY_PATH), any(),
                eq(InvoiceBuyerCallDto.class), eq(7L), eq(3L))).thenThrow(error);
    }

    private static int code(Runnable call) {
        try {
            call.run();
            fail();
            return 0;
        } catch (ApiException e) {
            return e.getErrorCode();
        }
    }

    @Test
    public void summaryWithMaskedCpf() {
        UserCallResponseDto user = new UserCallResponseDto();
        user.setName("Maria");
        user.setDocument("***.982.247-**");
        when(routerClient.exchange(eq(HttpMethod.GET), eq(UsersClient.USER_PATH), any(), eq(UserCallResponseDto.class),
                eq(7L))).thenReturn(ResponseEntity.ok(user));
        assertEquals("***.982.247-**", client.summary(UserId.of(7L)).getDocument());
        assertFalse(user.toString().contains("982"));
    }

    @Test
    public void summaryErrors() {
        when(routerClient.exchange(eq(HttpMethod.GET), eq(UsersClient.USER_PATH), any(), eq(UserCallResponseDto.class),
                eq(7L))).thenThrow(error(HttpStatus.NOT_FOUND, 2001))
                .thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY))
                .thenThrow(new ResourceAccessException("down"))
                .thenReturn(ResponseEntity.ok().build());
        assertEquals(5002, code(() -> client.summary(UserId.of(7L))));
        assertEquals(5008, code(() -> client.summary(UserId.of(7L))));
        assertEquals(5008, code(() -> client.summary(UserId.of(7L))));
        assertEquals(5008, code(() -> client.summary(UserId.of(7L))));
    }

    @Test
    public void invoiceIdentityAlwaysWithTheInternalAccount() {
        InvoiceBuyerCallDto buyer = new InvoiceBuyerCallDto("Maria", "52998224725");
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(UsersClient.INVOICE_IDENTITY_PATH), any(),
                eq(InvoiceBuyerCallDto.class), eq(7L), eq(3L))).thenReturn(ResponseEntity.ok(buyer));
        assertSame(buyer, client.invoiceIdentity(UserId.of(7L), 3L).orElse(null));
        verify(routerClient, never()).exchange(any(), any(), any(), any(), any());
        assertEquals("InvoiceBuyerCallDto(***)", buyer.toString());
    }

    @Test
    public void userGoneOrWithoutCpfIssuesTheInvoiceWithoutBuyer() {
        identityAnswers(error(HttpStatus.NOT_FOUND, 2001));
        assertEquals(Optional.empty(), client.invoiceIdentity(UserId.of(7L), 3L));
        reset(routerClient);
        identityAnswers(error(HttpStatus.UNPROCESSABLE_ENTITY, 2011));
        assertEquals(Optional.empty(), client.invoiceIdentity(UserId.of(7L), 3L));
    }

    @Test
    public void otherFailuresStopTheInvoice() {
        identityAnswers(error(HttpStatus.NOT_FOUND, 9999));
        assertEquals(5008, code(() -> client.invoiceIdentity(UserId.of(7L), 3L)));
        reset(routerClient);
        identityAnswers(error(HttpStatus.FORBIDDEN, 50011));
        assertEquals(5008, code(() -> client.invoiceIdentity(UserId.of(7L), 3L)));
        reset(routerClient);
        identityAnswers(new ResourceAccessException("down"));
        assertEquals(5008, code(() -> client.invoiceIdentity(UserId.of(7L), 3L)));
        reset(routerClient);
        when(routerClient.exchangeInternal(eq(HttpMethod.GET), eq(UsersClient.INVOICE_IDENTITY_PATH), any(),
                eq(InvoiceBuyerCallDto.class), eq(7L), eq(3L))).thenReturn(ResponseEntity.ok(new InvoiceBuyerCallDto()));
        assertEquals(5008, code(() -> client.invoiceIdentity(UserId.of(7L), 3L)));
    }
}
