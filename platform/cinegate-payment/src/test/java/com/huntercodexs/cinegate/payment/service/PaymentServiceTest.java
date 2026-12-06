package com.huntercodexs.cinegate.payment.service;

import com.huntercodexs.cinegate.payment.config.error.ApiException;
import com.huntercodexs.cinegate.payment.database.model.PaymentEntity;
import com.huntercodexs.cinegate.payment.database.repository.PaymentRepository;
import com.huntercodexs.cinegate.payment.domain.*;
import com.huntercodexs.cinegate.payment.dto.PaymentEventDto;
import com.huntercodexs.cinegate.payment.dto.PaymentRequestDto;
import com.huntercodexs.cinegate.payment.dto.PaymentResponseDto;
import com.huntercodexs.cinegate.payment.event.OrderNotifier;
import com.huntercodexs.cinegate.payment.gateway.PaymentGateway;
import com.huntercodexs.cinegate.payment.gateway.SimulatedPaymentGateway;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.*;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

public class PaymentServiceTest {

    /*public id (UUID, spec 025) built from a number, for readable fixtures*/
    static String uuid(long n) {
        return String.format("00000000-0000-4000-8000-%012d", n);
    }

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);

    private PaymentService service;
    private PaymentRepository repository;

    @Before
    public void setUp() {
        repository = mock(PaymentRepository.class);
        when(repository.save(any(PaymentEntity.class))).thenAnswer(i -> {
            PaymentEntity entity = i.getArgument(0);
            if (entity.getId() == null) {
                ReflectionTestUtils.setField(entity, "id", 3L);
            }
            return entity;
        });
        service = new PaymentService();
        service.repository = repository;
        SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();
        ReflectionTestUtils.setField(gateway, "clock", Clock.fixed(NOW, ZoneOffset.UTC));
        ReflectionTestUtils.setField(gateway, "defaultExpirationMinutes", 10L);
        service.gateway = gateway;
        service.notifier = mock(OrderNotifier.class);
        service.clock = Clock.fixed(NOW, ZoneOffset.UTC);
    }

    private static PaymentRequestDto request(String method, String token) {
        PaymentRequestDto request = new PaymentRequestDto();
        request.setOrderId(uuid(7));
        request.setAmount(new BigDecimal("64"));
        request.setMethod(method);
        request.setCardToken(token);
        return request;
    }

    private PaymentEntity stored(PaymentEntity payment) {
        ReflectionTestUtils.setField(payment, "id", 3L);
        ReflectionTestUtils.setField(payment, "publicId", uuid(3));
        when(repository.findById(3L)).thenReturn(Optional.of(payment));
        when(repository.findByPublicId(uuid(3))).thenReturn(Optional.of(payment));
        return payment;
    }

    private PaymentEntity pendingPix() {
        return stored(PaymentEntity.of(new Charge(OrderId.of(uuid(7)), Money.of("64"), PaymentMethod.PIX, null),
                GatewayResult.pending("SIM-PIX-1", "qr", LOCAL_NOW.plusMinutes(10)), LOCAL_NOW));
    }

    @Test
    public void approvedCardPaymentIsRecordedWithoutNotification() {
        PaymentResponseDto response = service.pay(request("CREDIT_CARD", "tok_visa"));
        assertEquals("APPROVED", response.getStatus());
        assertEquals(new BigDecimal("64.00"), response.getAmount());
        assertEquals(LOCAL_NOW, response.getSettledAt());
        verify(repository).save(any(PaymentEntity.class));
        verifyZeroInteractions(service.notifier);
    }

    @Test
    public void refusedPaymentIsAlsoRecorded() {
        PaymentResponseDto response = service.pay(request("CREDIT_CARD", "tok_declined"));
        assertEquals("REFUSED", response.getStatus());
        assertNotNull(response.getRefusalReason());
    }

    @Test
    public void pixIsPendingUntilTheReservationEnds() {
        PaymentRequestDto request = request("PIX", null);
        request.setExpiresAt(LOCAL_NOW.plusMinutes(8));

        PaymentResponseDto response = service.pay(request);

        assertEquals("PENDING", response.getStatus());
        assertNotNull(response.getPixQrCode());
        assertEquals(LOCAL_NOW.plusMinutes(8), response.getExpiresAt());
        assertNull(response.getSettledAt());
    }

    @Test(expected = IllegalArgumentException.class)
    public void pixExpirationMustBeInTheFuture() {
        PaymentRequestDto request = request("PIX", null);
        request.setExpiresAt(LOCAL_NOW);
        service.pay(request);
    }

    @Test
    public void approvedOrPendingPaymentBlocksAnotherOne() {
        when(repository.existsByOrderIdAndStatusIn(eqOrder(), anyCollection())).thenReturn(true);
        assertError(6002, () -> service.pay(request("PIX", null)));
        verify(repository, never()).save(any(PaymentEntity.class));
    }

    private static OrderId eqOrder() {
        return org.mockito.ArgumentMatchers.eq(OrderId.of(uuid(7)));
    }

    @Test
    public void settlementIsNotifiedToTheOrder() {
        pendingPix();
        PaymentResponseDto response = service.settlePix(3L, true);

        assertEquals("APPROVED", response.getStatus());
        ArgumentCaptor<PaymentEventDto> event = ArgumentCaptor.forClass(PaymentEventDto.class);
        verify(service.notifier).notifyAsync(event.capture());
        assertEquals(uuid(3), event.getValue().getPaymentId());
        assertEquals(uuid(7), event.getValue().getOrderId());
        assertEquals("APPROVED", event.getValue().getStatus());
        assertEquals(LOCAL_NOW, event.getValue().getSettledAt());
    }

    @Test
    public void settlingTwiceIsAConflict() {
        pendingPix();
        service.settlePix(3L, false);
        assertError(6005, () -> service.settlePix(3L, true));
        verify(service.notifier, times(1)).notifyAsync(any());
    }

    @Test
    public void expirationOnlyWhenDueAndNotified() {
        PaymentEntity payment = pendingPix();
        assertFalse(service.expirePix(3L));
        verifyZeroInteractions(service.notifier);

        service.clock = Clock.fixed(NOW.plusSeconds(600), ZoneOffset.UTC);
        assertTrue(service.expirePix(3L));
        assertEquals(PaymentStatus.EXPIRED, payment.getStatus());
        ArgumentCaptor<PaymentEventDto> event = ArgumentCaptor.forClass(PaymentEventDto.class);
        verify(service.notifier).notifyAsync(event.capture());
        assertEquals("EXPIRED", event.getValue().getStatus());
    }

    @Test
    public void refundIsIdempotent() {
        PaymentGateway gateway = mock(PaymentGateway.class);
        service.gateway = gateway;
        when(gateway.refund("SIM-1")).thenReturn("SIM-RF-1");
        stored(PaymentEntity.of(new Charge(OrderId.of(uuid(7)), Money.of("64"), PaymentMethod.CREDIT_CARD,
                CardToken.of("tok_visa")), GatewayResult.approved("SIM-1"), LOCAL_NOW));

        assertEquals("REFUNDED", service.refund(uuid(3)).getStatus());
        PaymentResponseDto again = service.refund(uuid(3));
        assertEquals("REFUNDED", again.getStatus());
        assertEquals("SIM-RF-1", again.getRefundId());
        verify(gateway, times(1)).refund(any());
    }

    @Test
    public void onlyApprovedPaymentsAreRefunded() {
        pendingPix();
        assertError(6004, () -> service.refund(uuid(3)));
    }

    @Test
    public void unknownPaymentIs404() {
        when(repository.findByPublicId(uuid(9))).thenReturn(Optional.empty());
        assertError(6001, () -> service.get(uuid(9)));
        assertError(6001, () -> service.refund(uuid(9)));
    }

    static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
