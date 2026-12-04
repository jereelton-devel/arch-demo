package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.Money;
import com.huntercodexs.cinegate.order.domain.PaymentId;
import com.huntercodexs.cinegate.order.domain.PaymentResult;
import com.huntercodexs.cinegate.order.dto.OrderPaymentRequestDto;
import com.huntercodexs.cinegate.order.dto.sales.PaymentCallRequestDto;
import com.huntercodexs.cinegate.order.dto.sales.PaymentCallResponseDto;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PaymentClientTest {

    private PaymentClient client;
    private RouterClient routerClient;
    private final OrderPaymentRequestDto pix = new OrderPaymentRequestDto();

    @Before
    public void setUp() {
        routerClient = mock(RouterClient.class);
        client = new PaymentClient();
        client.routerClient = routerClient;
        pix.setMethod("PIX");
    }

    private void answers(Object result) {
        if (result instanceof RuntimeException) {
            when(routerClient.exchange(eq(HttpMethod.POST), eq(PaymentClient.PAYMENTS_PATH), any(),
                    eq(PaymentCallResponseDto.class))).thenThrow((RuntimeException) result);
        } else {
            when(routerClient.exchange(eq(HttpMethod.POST), eq(PaymentClient.PAYMENTS_PATH), any(),
                    eq(PaymentCallResponseDto.class))).thenReturn(ResponseEntity.ok((PaymentCallResponseDto) result));
        }
    }

    private static HttpClientErrorException error(HttpStatus status, int errorCode) {
        String body = "{\"errorCode\":" + errorCode + ",\"message\":\"m\"}";
        return new HttpClientErrorException(status, status.getReasonPhrase(), new HttpHeaders(),
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    @Test
    public void approvedAndRefusedAnswers() {
        answers(new PaymentCallResponseDto(5L, "APPROVED", null, null, null));
        assertEquals(PaymentResult.approved(PaymentId.of(5L)), client.pay(1L, Money.of("10"), card(), null));
    }

    private static OrderPaymentRequestDto card() {
        OrderPaymentRequestDto card = new OrderPaymentRequestDto();
        card.setMethod("CREDIT_CARD");
        card.setCardToken("tok_visa");
        return card;
    }

    @Test
    public void pixIsPendingAndCarriesTheReservationEnd() {
        LocalDateTime end = LocalDateTime.of(2026, 12, 3, 12, 10);
        ArgumentCaptor<Object> request = ArgumentCaptor.forClass(Object.class);
        when(routerClient.exchange(eq(HttpMethod.POST), eq(PaymentClient.PAYMENTS_PATH), request.capture(),
                eq(PaymentCallResponseDto.class))).thenReturn(ResponseEntity.ok(
                new PaymentCallResponseDto(8L, "PENDING", null, "qr", end)));

        PaymentResult result = client.pay(1L, Money.of("10"), pix, end);

        assertEquals(PaymentResult.pending(PaymentId.of(8L), "qr", end), result);
        assertEquals(end, ((PaymentCallRequestDto) request.getValue()).getExpiresAt());
    }

    @Test
    public void cardDoesNotSendTheExpiration() {
        ArgumentCaptor<Object> request = ArgumentCaptor.forClass(Object.class);
        when(routerClient.exchange(eq(HttpMethod.POST), eq(PaymentClient.PAYMENTS_PATH), request.capture(),
                eq(PaymentCallResponseDto.class))).thenReturn(ResponseEntity.ok(
                new PaymentCallResponseDto(9L, "APPROVED", null, null, null)));
        client.pay(1L, Money.of("10"), card(), LocalDateTime.of(2026, 12, 3, 12, 10));
        assertNull(((PaymentCallRequestDto) request.getValue()).getExpiresAt());
    }

    @Test
    public void pendingWithoutQrCodeIsAPaymentFailure() {
        expect(null, 5011, new PaymentCallResponseDto(10L, "PENDING", null, null, null));
    }

    @Test
    public void refusedAnswer() {
        answers(new PaymentCallResponseDto(6L, "REFUSED", "card declined", null, null));
        PaymentResult result = client.pay(1L, Money.of("10"), card(), null);
        assertFalse(result.isApproved());
        assertEquals("card declined", result.getRefusalReason());
    }

    @Test
    public void findAndRefund() {
        when(routerClient.exchange(eq(HttpMethod.GET), eq(PaymentClient.PAYMENT_PATH), any(),
                eq(PaymentCallResponseDto.class), eq(8L))).thenReturn(ResponseEntity.ok(
                new PaymentCallResponseDto(8L, "EXPIRED", null, null, null)));
        assertEquals(PaymentResult.Status.EXPIRED, client.find(PaymentId.of(8L)).getStatus());

        when(routerClient.exchangeInternal(eq(HttpMethod.POST), eq(PaymentClient.REFUND_PATH), any(),
                eq(PaymentCallResponseDto.class), eq(8L))).thenReturn(ResponseEntity.ok(
                new PaymentCallResponseDto(8L, "REFUNDED", null, null, null)));
        client.refund(PaymentId.of(8L));

        when(routerClient.exchangeInternal(eq(HttpMethod.POST), eq(PaymentClient.REFUND_PATH), any(),
                eq(PaymentCallResponseDto.class), eq(9L))).thenThrow(error(HttpStatus.CONFLICT, 6004));
        try {
            client.refund(PaymentId.of(9L));
            fail();
        } catch (ApiException e) {
            assertEquals(5011, e.getErrorCode());
        }
    }

    @Test
    public void paymentErrorsAreTranslated() {
        expect(error(HttpStatus.BAD_REQUEST, 6003), 5000);
        expect(error(HttpStatus.CONFLICT, 6002), 5010);
        expect(error(HttpStatus.INTERNAL_SERVER_ERROR, 6099), 5011);
        expect(new ResourceAccessException("timeout"), 5011);
    }

    private void expect(RuntimeException error, int errorCode) {
        expect(error, errorCode, null);
    }

    private void expect(RuntimeException error, int errorCode, PaymentCallResponseDto response) {
        setUp();
        answers(error != null ? error : response);
        try {
            client.pay(1L, Money.of("10"), pix, null);
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
