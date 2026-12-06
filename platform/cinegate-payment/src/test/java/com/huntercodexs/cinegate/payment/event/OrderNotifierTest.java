package com.huntercodexs.cinegate.payment.event;

import com.huntercodexs.cinegate.payment.config.router.RouterClient;
import com.huntercodexs.cinegate.payment.database.model.PaymentEntity;
import com.huntercodexs.cinegate.payment.database.repository.PaymentRepository;
import com.huntercodexs.cinegate.payment.dto.PaymentEventDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class OrderNotifierTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private static final String PATH = "/huntercodexs/api/v1/cinegate/internal/orders/{orderId}/payment-events";

    private OrderNotifier notifier;
    private PaymentEventDto event;
    private PaymentEntity payment;

    @Before
    public void setUp() {
        notifier = new OrderNotifier();
        notifier.routerClient = mock(RouterClient.class);
        notifier.repository = mock(PaymentRepository.class);
        notifier.clock = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
        notifier.path = PATH;
        notifier.maxAttempts = 3;
        notifier.backoffMs = 0;
        event = new PaymentEventDto();
        event.setPaymentId(uuid(3));
        event.setOrderId(uuid(7));
        event.setStatus("APPROVED");
        payment = mock(PaymentEntity.class);
        when(notifier.repository.findByPublicId(uuid(3))).thenReturn(Optional.of(payment));
    }

    @Test
    public void notifiesTheOrderThroughTheInternalRoute() {
        when(notifier.routerClient.exchangeInternal(eq(HttpMethod.POST), eq(PATH), eq(event), eq(String.class), eq(uuid(7))))
                .thenReturn(ResponseEntity.ok("{}"));

        assertTrue(notifier.notifyOrder(event));
        verify(payment).notified(LocalDateTime.of(2026, 12, 3, 12, 0));
        verify(notifier.repository).save(payment);
    }

    @Test
    public void retriesUpToTheMaximum() {
        when(notifier.routerClient.exchangeInternal(any(), any(), any(), any(), any()))
                .thenThrow(new ResourceAccessException("down"))
                .thenThrow(new HttpServerErrorException(HttpStatus.BAD_GATEWAY))
                .thenReturn(ResponseEntity.ok("{}"));
        assertTrue(notifier.notifyOrder(event));
        verify(notifier.routerClient, times(3)).exchangeInternal(any(), any(), any(), any(), any());
    }

    @Test
    public void givesUpAfterTheMaximum() {
        when(notifier.routerClient.exchangeInternal(any(), any(), any(), any(), any()))
                .thenThrow(new ResourceAccessException("down"));
        assertFalse(notifier.notifyOrder(event));
        verify(notifier.routerClient, times(3)).exchangeInternal(any(), any(), any(), any(), any());
        verify(payment, never()).notified(any());
    }
}
