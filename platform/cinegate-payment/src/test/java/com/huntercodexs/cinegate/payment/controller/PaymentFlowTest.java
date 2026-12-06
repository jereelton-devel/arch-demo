package com.huntercodexs.cinegate.payment.controller;

import com.huntercodexs.cinegate.payment.config.error.ApiError;
import com.huntercodexs.cinegate.payment.config.error.ApiException;
import com.huntercodexs.cinegate.payment.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.payment.dto.PaymentRequestDto;
import com.huntercodexs.cinegate.payment.dto.PaymentResponseDto;
import com.huntercodexs.cinegate.payment.service.PaymentService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of CINEGATE-PAYMENT for PIX and refund (spec 003). Service mocked; no database.
 */
public class PaymentFlowTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private static final String API = "/huntercodexs/api/v1/cinegate";

    private PaymentService service;
    private MockMvc mvc;

    @Before
    public void setUp() {
        service = mock(PaymentService.class);
        PaymentController payments = new PaymentController();
        payments.service = service;
        InternalPaymentController internal = new InternalPaymentController();
        internal.service = service;
        mvc = MockMvcBuilders.standaloneSetup(payments, internal)
                .addPlaceholderValue("api.prefix", API)
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static PaymentResponseDto payment(String status) {
        PaymentResponseDto dto = new PaymentResponseDto();
        dto.setId(uuid(3));
        dto.setOrderId(uuid(7));
        dto.setStatus(status);
        return dto;
    }

    @Test
    public void pixIsCreatedPendingWithTheRequestedExpiration() throws Exception {
        PaymentResponseDto pending = payment("PENDING");
        pending.setPixQrCode("qr");
        when(service.pay(any())).thenReturn(pending);

        mvc.perform(post(API + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":\"00000000-0000-4000-8000-000000000007\",\"amount\":64,\"method\":\"PIX\",\"expiresAt\":\"2026-12-03T12:10:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.pixQrCode").value("qr"));

        ArgumentCaptor<PaymentRequestDto> request = ArgumentCaptor.forClass(PaymentRequestDto.class);
        verify(service).pay(request.capture());
        assertEquals(LocalDateTime.of(2026, 12, 3, 12, 10), request.getValue().getExpiresAt());
    }

    @Test
    public void simulatePix() throws Exception {
        when(service.simulatePix(uuid(3), true)).thenReturn(payment("APPROVED"));
        mvc.perform(post(API + "/payments/00000000-0000-4000-8000-000000000003/simulate-pix").contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        when(service.simulatePix(uuid(4), false)).thenThrow(new ApiException(ApiError.NOT_PENDING));
        mvc.perform(post(API + "/payments/00000000-0000-4000-8000-000000000004/simulate-pix").contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6005));

        mvc.perform(post(API + "/payments/00000000-0000-4000-8000-000000000003/simulate-pix").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(6000));
    }

    @Test
    public void concurrentSettlementIsAConflict() throws Exception {
        when(service.simulatePix(uuid(3), true)).thenThrow(new ObjectOptimisticLockingFailureException("payments", 3L));
        mvc.perform(post(API + "/payments/00000000-0000-4000-8000-000000000003/simulate-pix").contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6005));
    }

    @Test
    public void internalRefund() throws Exception {
        when(service.refund(uuid(3))).thenReturn(payment("REFUNDED"));
        mvc.perform(post(API + "/internal/payments/00000000-0000-4000-8000-000000000003/refund"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));

        when(service.refund(uuid(4))).thenThrow(new ApiException(ApiError.NOT_REFUNDABLE));
        mvc.perform(post(API + "/internal/payments/00000000-0000-4000-8000-000000000004/refund"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6004));
    }

    @Test
    public void secondPaymentOfTheOrderIsAConflict() throws Exception {
        when(service.pay(any())).thenThrow(new ApiException(ApiError.ORDER_ALREADY_PAID));
        mvc.perform(post(API + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":\"00000000-0000-4000-8000-000000000007\",\"amount\":64,\"method\":\"PIX\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6002));
    }
}
