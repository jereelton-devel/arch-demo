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
import static org.junit.Assert.*;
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
    private MailerClient mailerClient;
    private OrderSettlement settlement;
    private MockMvc mvc;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        processed = mock(ProcessedPartnerEventRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        when(partnerClient.refundCharge(PARTNER, CODE)).thenReturn(charge(PartnerCharge.Status.REFUNDED));
        settlement = settlement(repository, partnerClient, mailerClient, NOW.plusMinutes(2));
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
        when(repository.findByPartnerIdAndReservationCode(PARTNER, CODE)).thenReturn(Collections.singletonList(order));
        return order;
    }

    private ResultActions partnerEvent(String eventId, String type) throws Exception {
        return partnerEvent(eventId, type, null);
    }

    private ResultActions partnerEvent(String eventId, String type, String charge) throws Exception {
        return mvc.perform(post(API + "/internal/partner-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"eventId\":\"" + eventId + "\",\"partnerId\":\"00000000-0000-4000-8000-000000000001\",\"type\":\"" + type + "\","
                        + "\"showtimeId\":\"1\",\"reservationCode\":\"abc\",\"occurredAt\":\"2026-12-03T12:01:00\""
                        + (charge == null ? "" : ",\"charge\":" + charge) + "}"));
    }

    private static final String PAID = "{\"chargeId\":\"c-1\",\"method\":\"PIX\",\"amount\":48.00,"
            + "\"transactionId\":\"TX-1\",\"paidAt\":\"2026-12-03T12:01:00\",\"invoiceNumber\":\"NFP-ABCDEF12\"}";

    /* ---------- charge events of the partner (spec 026) ---------- */

    @Test
    public void chargePaidPaysTheOrder() throws Exception {
        OrderEntity order = stored(pending(3L));
        partnerEvent("e1", "CHARGE_PAID", PAID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"))
                .andExpect(jsonPath("$.orders").value(1));
        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(PARTNER_INVOICE, order.getInvoiceNumber());
        assertEquals(2, order.getTickets().size());
        verifyZeroInteractions(partnerClient);
    }

    /*spec 018, R4: INVOICE_CANCELED marks the invoice of the refunded order, shown in the order*/
    @Test
    public void invoiceCanceledIsShownInTheOrder() throws Exception {
        OrderEntity order = stored(paid(3L));
        order.refundForCanceledShowtime(NOW);
        order.refunded(NOW);
        partnerEvent("e1", "INVOICE_CANCELED", "{\"chargeId\":\"c-1\",\"invoiceNumber\":\"NFP-ABCDEF12\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"))
                .andExpect(jsonPath("$.orders").value(1));
        assertEquals(java.time.LocalDateTime.of(2026, 12, 3, 12, 1), order.getInvoiceCanceledAt());
        partnerEvent("e2", "INVOICE_CANCELED", "{\"chargeId\":\"c-1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5017));
        when(processed.existsByPartnerIdAndEventId(PARTNER, "e1")).thenReturn(true);
        partnerEvent("e1", "INVOICE_CANCELED", "{\"chargeId\":\"c-1\",\"invoiceNumber\":\"NFP-ABCDEF12\"}")
                .andExpect(jsonPath("$.status").value("DUPLICATE"));
    }

    @Test
    public void chargeExpiredCancelsAndReleases() throws Exception {
        OrderEntity order = stored(pending(3L));
        partnerEvent("e1", "CHARGE_EXPIRED", "{\"chargeId\":\"c-1\"}").andExpect(status().isOk());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        verify(partnerClient).release(PARTNER, CODE);
    }

    @Test
    public void chargePaidAfterExpirationIsRefunded() throws Exception {
        OrderEntity order = stored(pending(3L));
        order.cancelFor(CancelReason.EXPIRED, NOW);
        partnerEvent("e1", "CHARGE_PAID", PAID).andExpect(status().isOk());
        assertEquals(OrderStatus.CANCELED, order.getStatus());
        assertNotNull(order.getLateChargeAt());
        assertNotNull(order.getRefundedAt());
        verify(partnerClient).refundCharge(PARTNER, CODE);
    }

    @Test
    public void unreachablePartnerOnTheRefundStillAcceptsTheEvent() throws Exception {
        OrderEntity order = stored(pending(3L));
        order.cancelFor(CancelReason.EXPIRED, NOW);
        when(partnerClient.refundCharge(PARTNER, CODE)).thenThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL));
        partnerEvent("e1", "CHARGE_PAID", PAID).andExpect(status().isOk());
        assertTrue("refund retried by the reconciliation", order.isRefundPending());
    }

    @Test
    public void concurrentChangeAsksForANewDelivery() throws Exception {
        stored(pending(3L));
        when(repository.save(any(OrderEntity.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(OrderEntity.class, 3L));
        partnerEvent("e1", "CHARGE_REFUSED", "{\"chargeId\":\"c-1\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5020));
    }

    /* ---------- reservation and showtime events ---------- */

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
        verify(partnerClient).refundCharge(PARTNER, CODE);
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
        partnerEvent("e1", "CHARGE_PAID", "{\"chargeId\":\"c-1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5017));
        partnerEvent("e1", "SOLD_OUT")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5017));
        mvc.perform(post(API + "/internal/partner-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"SEATS_CHANGED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
        /*the old PAYMENT callback no longer exists (spec 026)*/
        mvc.perform(post(API + "/internal/orders/" + uuid(3) + "/payment-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isNotFound());
    }
}
