package com.huntercodexs.archdemo.payment.controller;

import com.huntercodexs.archdemo.payment.config.error.ApiError;
import com.huntercodexs.archdemo.payment.config.error.ApiException;
import com.huntercodexs.archdemo.payment.config.error.ApiExceptionHandler;
import com.huntercodexs.archdemo.payment.dto.PaymentRequestDto;
import com.huntercodexs.archdemo.payment.dto.PaymentResponseDto;
import com.huntercodexs.archdemo.payment.service.PaymentService;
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
 * HTTP contract of SERVICE-PAYMENT for PIX and refund (spec 003). Service mocked; no database.
 */
public class PaymentFlowTest {

    private static final String API = "/huntercodexs/arch-demo/service-payment/api";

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
        dto.setId(3L);
        dto.setOrderId(7L);
        dto.setStatus(status);
        return dto;
    }

    @Test
    public void pixIsCreatedPendingWithTheRequestedExpiration() throws Exception {
        PaymentResponseDto pending = payment("PENDING");
        pending.setPixQrCode("qr");
        when(service.pay(any())).thenReturn(pending);

        mvc.perform(post(API + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":7,\"amount\":64,\"method\":\"PIX\",\"expiresAt\":\"2026-12-03T12:10:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.pixQrCode").value("qr"));

        ArgumentCaptor<PaymentRequestDto> request = ArgumentCaptor.forClass(PaymentRequestDto.class);
        verify(service).pay(request.capture());
        assertEquals(LocalDateTime.of(2026, 12, 3, 12, 10), request.getValue().getExpiresAt());
    }

    @Test
    public void simulatePix() throws Exception {
        when(service.settlePix(3L, true)).thenReturn(payment("APPROVED"));
        mvc.perform(post(API + "/payments/3/simulate-pix").contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        when(service.settlePix(4L, false)).thenThrow(new ApiException(ApiError.NOT_PENDING));
        mvc.perform(post(API + "/payments/4/simulate-pix").contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6005));

        mvc.perform(post(API + "/payments/3/simulate-pix").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(6000));
    }

    @Test
    public void concurrentSettlementIsAConflict() throws Exception {
        when(service.settlePix(3L, true)).thenThrow(new ObjectOptimisticLockingFailureException("payments", 3L));
        mvc.perform(post(API + "/payments/3/simulate-pix").contentType(MediaType.APPLICATION_JSON)
                .content("{\"approve\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6005));
    }

    @Test
    public void internalRefund() throws Exception {
        when(service.refund(3L)).thenReturn(payment("REFUNDED"));
        mvc.perform(post(API + "/internal/payments/3/refund"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));

        when(service.refund(4L)).thenThrow(new ApiException(ApiError.NOT_REFUNDABLE));
        mvc.perform(post(API + "/internal/payments/4/refund"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6004));
    }

    @Test
    public void secondPaymentOfTheOrderIsAConflict() throws Exception {
        when(service.pay(any())).thenThrow(new ApiException(ApiError.ORDER_ALREADY_PAID));
        mvc.perform(post(API + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":7,\"amount\":64,\"method\":\"PIX\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(6002));
    }
}
