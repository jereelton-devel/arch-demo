package com.huntercodexs.cinegate.order.controller;

import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.database.repository.ProcessedPartnerEventRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.service.OrderEventService;
import com.huntercodexs.cinegate.order.service.OrderSettlement;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static com.huntercodexs.cinegate.order.OrderFixtures.*;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the internal callbacks (spec 003): real OrderEventService and OrderSettlement; clients and
 * repositories mocked.
 */
public class InternalOrderFlowTest {

    private static final String API = "/huntercodexs/api/v1/cinegate";

    private OrderRepository repository;
    private ProcessedPartnerEventRepository processed;
    private PartnerIntegrationClient partnerClient;
    private PaymentClient paymentClient;
    private MailerClient mailerClient;
    private OrderSettlement settlement;
    private MockMvc mvc;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        processed = mock(ProcessedPartnerEventRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        paymentClient = mock(PaymentClient.class);
        mailerClient = mock(MailerClient.class);
        InvoiceClient invoiceClient = mock(InvoiceClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(invoiceClient.issue(anyString(), any(), any(), any(), isNull())).thenReturn(InvoiceNumber.of("SIM-2026-ABCDEF12"));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        settlement = settlement(repository, partnerClient, paymentClient, invoiceClient, mailerClient, NOW.plusMinutes(2));
        OrderEventService service = new OrderEventService();
        ReflectionTestUtils.setField(service, "repository", repository);
        ReflectionTestUtils.setField(service, "processedEvents", processed);
        ReflectionTestUtils.setField(service, "settlement", settlement);
        ReflectionTestUtils.setField(service, "mailerClient", mailerClient);
        InternalOrderController controller = new InternalOrderController();
        controller.service = service;
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .addPlaceholderValue("api.prefix", API)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private OrderEntity stored(OrderEntity order) {
        when(repository.findByPublicId(order.getPublicId())).thenReturn(Optional.of(order));
        return order;
    }

    private ResultActions paymentEvent(long orderId, String status) throws Exception {
        return mvc.perform(post(API + "/internal/orders/" + uuid(orderId) + "/payment-events")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"paymentId\":\"" + uuid(13) + "\",\"orderId\":\"" + uuid(orderId) + "\",\"status\":\"" + status + "\","
                        + "\"transactionId\":\"SIM-PIX-1\",\"settledAt\":\"2026-12-03T12:02:00\"}"));
    }

    private ResultActions partnerEvent(String eventId, String type) throws Exception {
        return mvc.perform(post(API + "/internal/partner-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"eventId\":\"" + eventId + "\",\"partnerId\":\"00000000-0000-4000-8000-000000000001\",\"type\":\"" + type + "\","
                        + "\"showtimeId\":\"1\",\"reservationCode\":\"abc\",\"occurredAt\":\"2026-12-03T12:01:00\"}"));
    }

    @Test
    public void pixApprovedPaysTheOrder() throws Exception {
        stored(pixPending(3L));
        paymentEvent(3, "APPROVED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.invoiceNumber").value("SIM-2026-ABCDEF12"))
                .andExpect(jsonPath("$.tickets.length()").value(2))
                .andExpect(jsonPath("$.pix").doesNotExist());
        verify(partnerClient).confirm(PARTNER, CODE);
    }

    @Test
    public void pixExpiredCancelsAndReleases() throws Exception {
        stored(pixPending(3L));
        paymentEvent(3, "EXPIRED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.cancelReason").value("EXPIRED"));
        verify(partnerClient).release(PARTNER, CODE);
    }

    @Test
    public void pixPaidAfterExpirationIsRefunded() throws Exception {
        OrderEntity order = stored(pixPending(3L));
        order.cancelFor(CancelReason.EXPIRED, NOW);
        paymentEvent(3, "APPROVED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));
        verify(paymentClient).refund(PIX_PAYMENT);
    }

    @Test
    public void seatsLostAfterThePixAreRefunded() throws Exception {
        stored(pixPending(3L));
        doThrow(new ApiException(ApiError.RESERVATION_EXPIRED)).when(partnerClient).confirm(PARTNER, CODE);
        paymentEvent(3, "APPROVED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.cancelReason").value("RESERVATION_LOST"))
                .andExpect(jsonPath("$.refundRequestedAt").value("2026-12-03T12:02:00"))
                .andExpect(jsonPath("$.refundedAt").value("2026-12-03T12:02:00"));
        verify(paymentClient).refund(PIX_PAYMENT);
    }

    @Test
    public void unreachablePartnerAsksForANewDelivery() throws Exception {
        stored(pixPending(3L));
        doThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL)).when(partnerClient).confirm(PARTNER, CODE);
        paymentEvent(3, "APPROVED")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errorCode").value(5009));
    }

    @Test
    public void concurrentChangeAsksForANewDelivery() throws Exception {
        stored(pixPending(3L));
        when(repository.save(any(OrderEntity.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(OrderEntity.class, 3L));
        paymentEvent(3, "REFUSED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5020));
    }

    @Test
    public void reservationExpiredEventCancelsTheOrder() throws Exception {
        OrderEntity order = confirmed(3L);
        when(repository.findByPartnerIdAndReservationCode(PARTNER, CODE)).thenReturn(Collections.singletonList(order));
        partnerEvent("e1", "RESERVATION_EXPIRED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"))
                .andExpect(jsonPath("$.orders").value(1));
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
    }

    @Test
    public void showtimeCanceledRefundsThePaidOrder() throws Exception {
        OrderEntity order = paid(3L);
        when(repository.findByPartnerIdAndShowtimeId(PARTNER, SHOWTIME)).thenReturn(Collections.singletonList(order));
        partnerEvent("e2", "SHOWTIME_CANCELED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders").value(1));
        assertEquals(OrderStatus.REFUNDED, order.getStatus());
        verify(paymentClient).refund(PaymentId.of(uuid(11)));
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Sessão cancelada - pedido " + uuid(3)), any());
    }

    @Test
    public void repeatedPartnerEvent() throws Exception {
        when(processed.existsByPartnerIdAndEventId(PARTNER, "e1")).thenReturn(true);
        partnerEvent("e1", "SHOWTIME_CANCELED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"));
    }

    @Test
    public void invalidCallbacks() throws Exception {
        stored(pixPending(3L));
        paymentEvent(3, "PENDING")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5017));
        partnerEvent("e1", "SOLD_OUT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5017));
        mvc.perform(post(API + "/internal/partner-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"SEATS_CHANGED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
        when(repository.findByPublicId(uuid(9))).thenReturn(Optional.empty());
        paymentEvent(9, "APPROVED")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(5001));
    }
}
