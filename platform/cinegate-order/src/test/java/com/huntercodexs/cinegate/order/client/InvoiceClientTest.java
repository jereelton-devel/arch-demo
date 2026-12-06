package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.Money;
import com.huntercodexs.cinegate.order.domain.PartnerId;
import com.huntercodexs.cinegate.order.dto.sales.InvoiceCallResponseDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Spec 002, B3: a repeated issue of an order that already has an invoice reuses it (409 7002). */
public class InvoiceClientTest {

    private static final String LIST = InvoiceClient.INVOICES_PATH + "?orderId={orderId}";

    private InvoiceClient client;
    private RouterClient routerClient;

    @Before
    public void setUp() {
        routerClient = mock(RouterClient.class);
        client = new InvoiceClient();
        client.routerClient = routerClient;
    }

    private static HttpClientErrorException error(HttpStatus status, int errorCode) {
        String body = "{\"errorCode\":" + errorCode + ",\"message\":\"m\"}";
        return new HttpClientErrorException(status, status.getReasonPhrase(), new HttpHeaders(),
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    private static InvoiceCallResponseDto invoice(String number) {
        InvoiceCallResponseDto dto = new InvoiceCallResponseDto();
        dto.setId(uuid(1));
        dto.setNumber(number);
        return dto;
    }

    private String issue() {
        return client.issue(uuid(10), PartnerId.of(uuid(1)), Money.of(new BigDecimal("50.00")), "Pedido 10").toString();
    }

    private void postAnswers(RuntimeException error) {
        when(routerClient.exchange(eq(HttpMethod.POST), eq(InvoiceClient.INVOICES_PATH), any(),
                eq(InvoiceCallResponseDto.class))).thenThrow(error);
    }

    @Test
    public void issued() {
        when(routerClient.exchange(eq(HttpMethod.POST), eq(InvoiceClient.INVOICES_PATH), any(),
                eq(InvoiceCallResponseDto.class))).thenReturn(ResponseEntity.ok(invoice("SIM-2026-AAAA0001")));
        assertEquals("SIM-2026-AAAA0001", issue());
    }

    @Test
    public void alreadyIssuedReusesTheExistingInvoice() {
        postAnswers(error(HttpStatus.CONFLICT, 7002));
        when(routerClient.exchange(eq(HttpMethod.GET), eq(LIST), isNull(), eq(InvoiceCallResponseDto[].class), eq(uuid(10))))
                .thenReturn(ResponseEntity.ok(new InvoiceCallResponseDto[]{invoice("SIM-2026-BBBB0002")}));
        assertEquals("SIM-2026-BBBB0002", issue());
    }

    @Test
    public void alreadyIssuedButTheLookupFails() {
        postAnswers(error(HttpStatus.CONFLICT, 7002));
        when(routerClient.exchange(eq(HttpMethod.GET), eq(LIST), isNull(), eq(InvoiceCallResponseDto[].class), eq(uuid(10))))
                .thenThrow(new ResourceAccessException("timeout"));
        assertFails();
    }

    @Test
    public void alreadyIssuedButNotListed() {
        postAnswers(error(HttpStatus.CONFLICT, 7002));
        when(routerClient.exchange(eq(HttpMethod.GET), eq(LIST), isNull(), eq(InvoiceCallResponseDto[].class), eq(uuid(10))))
                .thenReturn(ResponseEntity.ok(new InvoiceCallResponseDto[0]));
        assertFails();
    }

    @Test
    public void otherConflictOrErrorsFail() {
        postAnswers(error(HttpStatus.CONFLICT, 7099));
        assertFails();
        verify(routerClient, never()).exchange(eq(HttpMethod.GET), any(), any(), any(), any());
    }

    @Test
    public void validationErrorFails() {
        postAnswers(error(HttpStatus.BAD_REQUEST, 7000));
        assertFails();
    }

    private void assertFails() {
        try {
            issue();
            fail("expected INVOICE_SERVICE_FAIL");
        } catch (ApiException e) {
            assertEquals(ApiError.INVOICE_SERVICE_FAIL.getErrorCode(), e.getErrorCode());
        }
    }

    /*spec 016: the buyer goes in the body only with "CPF na nota"*/
    @Test
    public void buyerOnlyWhenChosen() {
        org.mockito.ArgumentCaptor<Object> body = org.mockito.ArgumentCaptor.forClass(Object.class);
        when(routerClient.exchange(eq(HttpMethod.POST), eq(InvoiceClient.INVOICES_PATH), body.capture(),
                eq(InvoiceCallResponseDto.class))).thenReturn(ResponseEntity.ok(invoice("SIM-2026-AAAA0001")));
        issue();
        assertNull(((com.huntercodexs.cinegate.order.dto.sales.InvoiceCallRequestDto) body.getValue()).getBuyer());
        com.huntercodexs.cinegate.order.dto.sales.InvoiceBuyerCallDto buyer =
                new com.huntercodexs.cinegate.order.dto.sales.InvoiceBuyerCallDto("Maria", "52998224725");
        client.issue(uuid(10), PartnerId.of(uuid(1)), Money.of(new BigDecimal("50.00")), "Pedido 10", buyer);
        assertSame(buyer, ((com.huntercodexs.cinegate.order.dto.sales.InvoiceCallRequestDto) body.getValue()).getBuyer());
    }
}
