package com.huntercodexs.cinegate.order.controller;

import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import java.util.Collections;
import com.huntercodexs.cinegate.order.service.OrderEventService;
import com.huntercodexs.cinegate.order.database.repository.ProcessedPartnerEventRepository;
import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.service.OrderService;
import com.huntercodexs.cinegate.order.service.OrderSettlement;
import com.huntercodexs.cinegate.order.service.SalesRules;
import org.junit.Before;
import org.junit.Test;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the checkout (specs 003 and 026): reserve -> ticket types -> confirm -> charge asked to the partner
 * (card checkout or PIX of the partner) -> partner event -> PAID. Real OrderService and OrderEventService; clients and
 * repository mocked (no database, no network).
 */
public class OrderFlowTest {

    private static final String API = "/huntercodexs/api/v1/cinegate";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);
    private static final LocalDateTime EXPIRES = NOW.plusMinutes(10);
    private static final PartnerId PARTNER = PartnerId.of(uuid(1));
    private static final ShowtimeId SHOWTIME = ShowtimeId.of("1");
    private static final SeatSelection SEATS = SeatSelection.of(Arrays.asList("F7", "F8"));
    private static final String TICKETS = "{\"quantity\":2,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"INTEIRA\"},"
            + "{\"seat\":\"F8\",\"ticketType\":\"MEIA_ESTUDANTE\"}]}";

    private OrderService service;
    private OrderSettlement settlement;
    private OrderRepository repository;
    private PartnerIntegrationClient partnerClient;
    private MailerClient mailerClient;
    private UsersClient usersClient;
    private final AtomicReference<OrderEntity> stored = new AtomicReference<>();
    private MockMvc mvc;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            if (order.getId() == null) {
                ReflectionTestUtils.setField(order, "id", 3L);
                ReflectionTestUtils.setField(order, "publicId", uuid(3));
            }
            stored.set(order);
            return order;
        });
        when(repository.findByPublicId(uuid(3))).thenAnswer(invocation -> Optional.ofNullable(stored.get()));
        when(repository.findByOrderKey(any())).thenAnswer(invocation -> Optional.ofNullable(stored.get())
                .filter(order -> order.getOrderKey().equals(invocation.getArgument(0))));
        when(partnerClient.showtime(PARTNER, SHOWTIME)).thenReturn(new Showtime(SHOWTIME, "Filme",
                LocalDateTime.of(2026, 12, 4, 19, 0), Money.of("32"),
                Arrays.asList(new TicketType(TicketTypeCode.of("INTEIRA"), "Inteira", Money.of("32")),
                        new TicketType(TicketTypeCode.of("MEIA_ESTUDANTE"), "Meia-entrada estudante", Money.of("16"))),
                new HashSet<>(SEATS.seats())));
        when(partnerClient.reserve(eq(PARTNER), eq(SHOWTIME), eq(SEATS), any()))
                .thenReturn(new Reservation(ReservationCode.of("abc"), SEATS, EXPIRES));

        settlement = new OrderSettlement();
        ReflectionTestUtils.setField(settlement, "repository", repository);
        ReflectionTestUtils.setField(settlement, "partnerClient", partnerClient);
        ReflectionTestUtils.setField(settlement, "mailerClient", mailerClient);
        usersClient = mock(UsersClient.class);
        ReflectionTestUtils.setField(settlement, "usersClient", usersClient);
        service = new OrderService();
        ReflectionTestUtils.setField(service, "repository", repository);
        ReflectionTestUtils.setField(service, "usersClient", usersClient);
        ReflectionTestUtils.setField(service, "partnerClient", partnerClient);
        ReflectionTestUtils.setField(service, "settlement", settlement);
        ReflectionTestUtils.setField(service, "rules", new SalesRules());
        OrderEventService events = new OrderEventService();
        ReflectionTestUtils.setField(events, "repository", repository);
        ReflectionTestUtils.setField(events, "processedEvents", mock(ProcessedPartnerEventRepository.class));
        ReflectionTestUtils.setField(events, "settlement", settlement);
        ReflectionTestUtils.setField(events, "mailerClient", mailerClient);
        ReflectionTestUtils.setField(service, "events", events);
        when(repository.findByPartnerIdAndReservationCode(PARTNER, ReservationCode.of("abc")))
                .thenAnswer(invocation -> stored.get() == null ? Collections.emptyList()
                        : Collections.singletonList(stored.get()));
        at(NOW);
        OrderController controller = new OrderController();
        controller.service = service;
        InternalOrderController internal = new InternalOrderController();
        internal.service = events;
        mvc = MockMvcBuilders.standaloneSetup(controller, internal)
                .addPlaceholderValue("api.prefix", API)
                .setControllerAdvice(new ApiExceptionHandler())
                /*same date format as Spring Boot (ISO-8601, not timestamps)*/
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
                .build();
    }

    private void at(LocalDateTime time) {
        ReflectionTestUtils.setField(settlement, "clock", Clock.fixed(time.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    }

    private void reserve() throws Exception {
        mvc.perform(post(API + "/orders").header("Idempotency-Key", "key-1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":\"00000000-0000-4000-8000-000000000007\",\"partnerId\":\"00000000-0000-4000-8000-000000000001\",\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-03T12:10:00"))
                .andExpect(jsonPath("$.ticketTypes.length()").value(2))
                .andExpect(jsonPath("$.ticketTypes[1].price").value(16))
                .andExpect(jsonPath("$.total").doesNotExist());
    }

    private void chooseAndConfirm() throws Exception {
        reserve();
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").contentType(MediaType.APPLICATION_JSON).content(TICKETS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(48))
                .andExpect(jsonPath("$.items[1].ticketType").value("MEIA_ESTUDANTE"));
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/confirm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    private static PartnerCharge pendingCharge(ChargeMethod method) {
        return new PartnerCharge(ChargeId.of("c-1"), PartnerCharge.Status.PENDING, method,
                method != ChargeMethod.PIX ? "http://partner/checkout/c-1/pay" : null,
                method == ChargeMethod.PIX ? "PIX-PARTNER-SIM|c-1|48.00" : null, EXPIRES, null, null, null);
    }

    /*the partner tells the outcome of the charge (forwarded by CINEGATE-PARTNER-INTEGRATION)*/
    private org.springframework.test.web.servlet.ResultActions chargeEvent(String eventId, String type, String extra)
            throws Exception {
        return mvc.perform(post(API + "/internal/partner-events").contentType(MediaType.APPLICATION_JSON)
                .content("{\"eventId\":\"" + eventId + "\",\"partnerId\":\"" + uuid(1) + "\",\"type\":\"" + type
                        + "\",\"showtimeId\":\"1\",\"reservationCode\":\"abc\",\"occurredAt\":\"2026-12-03T12:01:00\","
                        + "\"charge\":{\"chargeId\":\"c-1\"" + extra + "}}"));
    }

    private static final String PAID_DATA = ",\"method\":\"CREDIT_CARD\",\"amount\":48.00,\"transactionId\":\"TX-1\","
            + "\"paidAt\":\"2026-12-03T12:01:00\"";

    /*spec 043: the debit card goes to the same checkout of the partner; the bank of the card authorizes it there*/
    @Test
    public void debitCardCheckoutInThePartner() throws Exception {
        chooseAndConfirm();
        when(partnerClient.requestCharge(PARTNER, ReservationCode.of("abc"), Money.of("48"), ChargeMethod.DEBIT_CARD,
                EXPIRES)).thenReturn(pendingCharge(ChargeMethod.DEBIT_CARD));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);

        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"DEBIT_CARD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.charge.method").value("DEBIT_CARD"))
                .andExpect(jsonPath("$.charge.checkoutUrl").value("http://partner/checkout/c-1/pay"))
                .andExpect(jsonPath("$.charge.pixQrCode").doesNotExist());

        chargeEvent("e1", "CHARGE_PAID", PAID_DATA.replace("CREDIT_CARD", "DEBIT_CARD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders").value(1));
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003"))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.payment.method").value("DEBIT_CARD"));
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"BOLETO\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void cardCheckoutInThePartner() throws Exception {
        chooseAndConfirm();
        when(partnerClient.requestCharge(PARTNER, ReservationCode.of("abc"), Money.of("48"), ChargeMethod.CREDIT_CARD,
                EXPIRES)).thenReturn(pendingCharge(ChargeMethod.CREDIT_CARD));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);

        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CREDIT_CARD\",\"cardToken\":\"tok_visa\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.charge.method").value("CREDIT_CARD"))
                .andExpect(jsonPath("$.charge.checkoutUrl").value("http://partner/checkout/c-1/pay"))
                .andExpect(jsonPath("$.charge.expiresAt").value("2026-12-03T12:10:00"))
                .andExpect(jsonPath("$.paymentId").doesNotExist())
                .andExpect(jsonPath("$.tickets.length()").value(0));

        chargeEvent("e1", "CHARGE_PAID", PAID_DATA + ",\"invoiceNumber\":\"NFP-1A2B3C4D\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"))
                .andExpect(jsonPath("$.orders").value(1));

        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003"))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.charge").doesNotExist())
                .andExpect(jsonPath("$.payment.method").value("CREDIT_CARD"))
                .andExpect(jsonPath("$.payment.transactionId").value("TX-1"))
                .andExpect(jsonPath("$.payment.paidAt").value("2026-12-03T12:01:00"))
                .andExpect(jsonPath("$.payment.amount").value(48))
                .andExpect(jsonPath("$.invoiceNumber").value("NFP-1A2B3C4D"))
                .andExpect(jsonPath("$.invoiceOverdue").value(false))
                .andExpect(jsonPath("$.invoiceCanceledAt").doesNotExist())
                .andExpect(jsonPath("$.tickets.length()").value(2))
                .andExpect(jsonPath("$.ticketsSent").value(true));
        /*D7: the partner sold the seats with the payment*/
        verify(partnerClient, never()).release(any(), any());
    }

    @Test
    public void pixCheckoutInThePartnerRefused() throws Exception {
        chooseAndConfirm();
        when(partnerClient.requestCharge(any(), any(), any(), eq(ChargeMethod.PIX), any()))
                .thenReturn(pendingCharge(ChargeMethod.PIX));

        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").contentType(MediaType.APPLICATION_JSON).content("{\"method\":\"PIX\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.charge.pixQrCode").value("PIX-PARTNER-SIM|c-1|48.00"))
                .andExpect(jsonPath("$.charge.checkoutUrl").doesNotExist());
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5007));

        chargeEvent("e1", "CHARGE_REFUSED", "").andExpect(status().isOk());
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003"))
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.cancelReason").value("PAYMENT_REFUSED"));
    }

    @Test
    public void lateChargeIsRefundedByThePartner() throws Exception {
        chooseAndConfirm();
        when(partnerClient.requestCharge(any(), any(), any(), any(), any())).thenReturn(pendingCharge(ChargeMethod.PIX));
        when(partnerClient.refundCharge(PARTNER, ReservationCode.of("abc")))
                .thenReturn(new PartnerCharge(ChargeId.of("c-1"), PartnerCharge.Status.REFUNDED, ChargeMethod.PIX, null,
                        null, null, "TX-1", NOW, null));
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"PIX\"}")).andExpect(status().isOk());
        chargeEvent("e1", "CHARGE_EXPIRED", "").andExpect(status().isOk());

        chargeEvent("e2", "CHARGE_PAID", PAID_DATA).andExpect(status().isOk());

        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003"))
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.cancelReason").value("EXPIRED"))
                .andExpect(jsonPath("$.lateChargeAt").exists())
                .andExpect(jsonPath("$.payment.transactionId").value("TX-1"))
                .andExpect(jsonPath("$.refundedAt").exists())
                .andExpect(jsonPath("$.tickets.length()").value(0));
    }

    @Test
    public void retryWithTheSameKeyReturnsTheSameOrder() throws Exception {
        reserve();
        reserve();
        verify(partnerClient, times(1)).reserve(any(), any(), any(), any());
    }

    @Test
    public void checkoutErrors() throws Exception {
        reserve();
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").contentType(MediaType.APPLICATION_JSON).content("{\"method\":\"PIX\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5010));
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/confirm"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(5014));
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":3,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"INTEIRA\"}]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(5016));
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":2,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"INTEIRA\"},"
                        + "{\"seat\":\"F8\",\"ticketType\":\"MEIA_IDOSO\"}]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(5015));
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":2,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"meia idoso\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
    }

    @Test
    public void confirmedOrderIsNotEditable() throws Exception {
        chooseAndConfirm();
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").contentType(MediaType.APPLICATION_JSON).content(TICKETS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5019));
    }

    @Test
    public void expiredReservationCancelsTheOrder() throws Exception {
        reserve();
        at(EXPIRES);
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").contentType(MediaType.APPLICATION_JSON).content(TICKETS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5013));
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003"))
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.cancelReason").value("EXPIRED"));
        verify(partnerClient).release(PARTNER, ReservationCode.of("abc"));
    }

    @Test
    public void invalidIdempotencyKey() throws Exception {
        mvc.perform(post(API + "/orders").header("Idempotency-Key", "a b").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":\"00000000-0000-4000-8000-000000000007\",\"partnerId\":\"00000000-0000-4000-8000-000000000001\",\"showtimeId\":\"1\",\"seats\":[\"F7\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
    }

    /* ---------- spec 015: logged customer (X-Customer-Id, set by the router) ---------- */

    private static final String CUSTOMER = "X-Customer-Id";
    private static final String ORDER_BODY_NO_USER = "{\"partnerId\":\"00000000-0000-4000-8000-000000000001\",\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}";

    private void customerReserves(String customer) throws Exception {
        mvc.perform(post(API + "/orders").header(CUSTOMER, customer).contentType(MediaType.APPLICATION_JSON)
                .content(ORDER_BODY_NO_USER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(customer))
                .andExpect(jsonPath("$.status").value("RESERVED"));
    }

    @Test
    public void customerBuysForItself() throws Exception {
        customerReserves("00000000-0000-4000-8000-000000000007");
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").header(CUSTOMER, "00000000-0000-4000-8000-000000000007").contentType(MediaType.APPLICATION_JSON)
                .content(TICKETS))
                .andExpect(status().isOk());
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/confirm").header(CUSTOMER, "00000000-0000-4000-8000-000000000007"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003").header(CUSTOMER, "00000000-0000-4000-8000-000000000007"))
                .andExpect(status().isOk());
    }

    @Test
    public void customerMaySendItsOwnUserIdButNoOther() throws Exception {
        mvc.perform(post(API + "/orders").header(CUSTOMER, "00000000-0000-4000-8000-000000000007").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":\"00000000-0000-4000-8000-000000000008\",\"partnerId\":\"00000000-0000-4000-8000-000000000001\",\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(5021));
        verify(partnerClient, never()).reserve(any(), any(), any(), any());

        mvc.perform(post(API + "/orders").header(CUSTOMER, "00000000-0000-4000-8000-000000000007").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":\"00000000-0000-4000-8000-000000000007\",\"partnerId\":\"00000000-0000-4000-8000-000000000001\",\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value("00000000-0000-4000-8000-000000000007"));
    }

    @Test
    public void operatorStillMustSendTheUserId() throws Exception {
        mvc.perform(post(API + "/orders").contentType(MediaType.APPLICATION_JSON).content(ORDER_BODY_NO_USER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000))
                .andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("userId")));
    }

    @Test
    public void ordersOfAnotherCustomerAreNotFound() throws Exception {
        customerReserves("00000000-0000-4000-8000-000000000007");
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003").header(CUSTOMER, "00000000-0000-4000-8000-000000000008"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").header(CUSTOMER, "00000000-0000-4000-8000-000000000008").contentType(MediaType.APPLICATION_JSON)
                .content(TICKETS))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/confirm").header(CUSTOMER, "00000000-0000-4000-8000-000000000008"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").header(CUSTOMER, "00000000-0000-4000-8000-000000000008").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"PIX\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/cancel").header(CUSTOMER, "00000000-0000-4000-8000-000000000008"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        verify(partnerClient, never()).release(any(), any());
        verify(partnerClient, never()).requestCharge(any(), any(), any(), any(), any());

        /*the operator (no header) still reaches every order*/
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003")).andExpect(status().isOk());
    }

    @Test
    public void customerListsOnlyItsOrders() throws Exception {
        customerReserves("00000000-0000-4000-8000-000000000007");
        when(repository.findByUserIdOrderByIdAsc(UserId.of(uuid(7)))).thenReturn(Collections.singletonList(stored.get()));
        mvc.perform(get(API + "/orders").param("userId", "00000000-0000-4000-8000-000000000009").header(CUSTOMER, "00000000-0000-4000-8000-000000000007"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(uuid(7)));
        verify(repository).findByUserIdOrderByIdAsc(UserId.of(uuid(7)));
        verify(repository, never()).findByUserIdOrderByIdAsc(UserId.of(uuid(9)));
        verify(repository, never()).findAllByOrderByIdAsc();
    }

    @Test
    public void customerListsItsOrdersPageByPageNewestFirst() throws Exception {
        customerReserves("00000000-0000-4000-8000-000000000007");
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(repository.findByUserId(eq(UserId.of(uuid(7))), pageable.capture()))
                .thenAnswer(call -> new PageImpl<>(Collections.singletonList(stored.get()), call.getArgument(1), 41));

        mvc.perform(get(API + "/orders").param("page", "2").param("size", "20").header(CUSTOMER, uuid(7)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "41"))
                .andExpect(header().string("X-Page", "2"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(uuid(7)));
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals(20, pageable.getValue().getPageSize());
        assertEquals(Sort.Direction.DESC, pageable.getValue().getSort().getOrderFor("id").getDirection());

        /*only page: 20 per page*/
        mvc.perform(get(API + "/orders").param("page", "0").header(CUSTOMER, uuid(7))).andExpect(status().isOk());
        assertEquals(20, pageable.getValue().getPageSize());
        verify(repository, never()).findAll(any(Pageable.class));
    }

    @Test
    public void invalidPageIsRejected() throws Exception {
        for (String[] params : new String[][]{{"-1", "20"}, {"0", "0"}, {"0", "101"}}) {
            mvc.perform(get(API + "/orders").param("page", params[0]).param("size", params[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value(5000));
        }
    }

    @Test
    public void operatorPagesEveryOrder() throws Exception {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        mvc.perform(get(API + "/orders").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "0"))
                .andExpect(header().string("X-Page", "0"));
    }

    @Test
    public void malformedCustomerHeader() throws Exception {
        mvc.perform(get(API + "/orders").header(CUSTOMER, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
    }

    /* ---------- holder of the tickets (spec 016) and invoice of the partner (spec 026) ---------- */

    private void chooseTickets() throws Exception {
        reserve();
        mvc.perform(put(API + "/orders/00000000-0000-4000-8000-000000000003/tickets").contentType(MediaType.APPLICATION_JSON).content(TICKETS))
                .andExpect(status().isOk());
    }

    private void user(String maskedDocument) {
        com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto user =
                new com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto();
        user.setId(uuid(7));
        user.setName("Maria da Silva Souza");
        user.setDocument(maskedDocument);
        when(usersClient.summary(UserId.of(uuid(7)))).thenReturn(user);
    }

    private String payInThePartner() throws Exception {
        when(partnerClient.requestCharge(any(), any(), any(), any(), any())).thenReturn(pendingCharge(ChargeMethod.CREDIT_CARD));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CREDIT_CARD\"}"))
                .andExpect(status().isOk());
        chargeEvent("e1", "CHARGE_PAID", PAID_DATA).andExpect(status().isOk());
        org.mockito.ArgumentCaptor<String> body = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Seus ingressos - pedido " + uuid(3)), body.capture());
        return body.getValue();
    }

    /*spec 026 (D1): the CPF for the invoice is informed by the customer in the partner checkout; the old choice is
    ignored and no personal data is read for the invoice*/
    @Test
    public void confirmIgnoresTheOldInvoiceChoice() throws Exception {
        chooseTickets();
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/confirm").contentType(MediaType.APPLICATION_JSON)
                .content("{\"documentOnInvoice\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.documentOnInvoice").doesNotExist());
        verify(usersClient, never()).summary(any());
    }

    @Test
    public void ticketsEmailMasksTheHolderAndWaitsForTheInvoice() throws Exception {
        user("***.982.247-**");
        chooseTickets();
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/confirm")).andExpect(status().isOk());

        String email = payInThePartner();

        org.junit.Assert.assertTrue(email, email.contains("Titular: Maria S. (CPF ***.982.247-**)\n"));
        org.junit.Assert.assertFalse(email.contains("Maria da Silva Souza"));
        org.junit.Assert.assertFalse("invoice of the partner not issued yet", email.contains("Nota:"));

        chargeEvent("e2", "INVOICE_ISSUED", ",\"invoiceNumber\":\"NFP-LATER001\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders").value(1));
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003"))
                .andExpect(jsonPath("$.invoiceNumber").value("NFP-LATER001"));

        /*spec 018, R4: the showtime is canceled, the partner refunds and cancels its invoice*/
        when(partnerClient.refundCharge(any(), any())).thenReturn(new PartnerCharge(ChargeId.of("c-1"),
                PartnerCharge.Status.REFUNDED, null, null, null, null, "TX-1", null, null));
        when(repository.findByPartnerIdAndShowtimeId(any(), any()))
                .thenAnswer(invocation -> Collections.singletonList(stored.get()));
        chargeEvent("e3", "SHOWTIME_CANCELED", "").andExpect(status().isOk());
        chargeEvent("e4", "INVOICE_CANCELED", ",\"invoiceNumber\":\"NFP-LATER001\"")
                .andExpect(jsonPath("$.orders").value(1));
        mvc.perform(get(API + "/orders/00000000-0000-4000-8000-000000000003"))
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.invoiceCanceledAt").exists())
                .andExpect(jsonPath("$.invoiceOverdue").value(false));
    }

    @Test
    public void holderUnavailableOnlyLeavesTheLineOut() throws Exception {
        when(usersClient.summary(UserId.of(uuid(7))))
                .thenThrow(new com.huntercodexs.cinegate.order.config.error.ApiException(
                        com.huntercodexs.cinegate.order.config.error.ApiError.USERS_SERVICE_FAIL));
        chooseTickets();
        mvc.perform(post(API + "/orders/00000000-0000-4000-8000-000000000003/confirm")).andExpect(status().isOk());
        String email = payInThePartner();
        org.junit.Assert.assertFalse(email.contains("Titular"));
    }

    /*spec 033: showtime with the end told by the partner and the seats of the room (total / AVAILABLE)*/
    private void showtimeAt(LocalDateTime startsAt, LocalDateTime endsAt, int total, int available) {
        when(partnerClient.showtime(PARTNER, SHOWTIME)).thenReturn(new Showtime(SHOWTIME, "Filme", startsAt, endsAt,
                total, available, Money.of("32"),
                Arrays.asList(new TicketType(TicketTypeCode.of("INTEIRA"), "Inteira", Money.of("32")),
                        new TicketType(TicketTypeCode.of("MEIA_ESTUDANTE"), "Meia-entrada estudante", Money.of("16"))),
                new HashSet<>(SEATS.seats())));
    }

    private org.springframework.test.web.servlet.ResultActions reserveWith(String extra) throws Exception {
        return mvc.perform(post(API + "/orders").header("Idempotency-Key", "key-1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":\"" + uuid(7) + "\",\"partnerId\":\"" + uuid(1)
                        + "\",\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]" + extra + "}"));
    }

    private org.springframework.test.web.servlet.ResultActions cancelWith(String body) throws Exception {
        return mvc.perform(post(API + "/orders/" + uuid(3) + "/cancel").contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /*bug fixed by spec 033: a showtime already over (or about to end) was still sold*/
    @Test
    public void showtimeAboutToEndOrOverIsNotSold() throws Exception {
        showtimeAt(NOW.minusMinutes(100), NOW.plusMinutes(40), 10, 10);
        reserveWith(",\"lateEntryAccepted\":true")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5025));
        showtimeAt(NOW.minusHours(3), NOW.minusHours(1), 10, 10);
        reserveWith(",\"lateEntryAccepted\":true").andExpect(jsonPath("$.errorCode").value(5025));
        /*D6: a partner that does not tell the end only sells until the start*/
        showtimeAt(NOW.minusMinutes(5), null, 10, 10);
        reserveWith(",\"lateEntryAccepted\":true").andExpect(jsonPath("$.errorCode").value(5025));
        verify(partnerClient, never()).reserve(any(), any(), any(), any());
    }

    @Test
    public void lateSaleNeedsTheCustomerAcceptance() throws Exception {
        showtimeAt(NOW.minusMinutes(30), NOW.plusMinutes(41), 10, 8);
        reserveWith("")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5026));
        reserveWith(",\"lateEntryAccepted\":false").andExpect(jsonPath("$.errorCode").value(5026));
        verify(partnerClient, never()).reserve(any(), any(), any(), any());

        reserveWith(",\"lateEntryAccepted\":true")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.endsAt").value("2026-12-03T12:41:00"))
                .andExpect(jsonPath("$.lateEntryAcceptedAt").value("2026-12-03T12:00:00"));
    }

    @Test
    public void lateSaleOnlyWithTheRoomFreeEnough() throws Exception {
        showtimeAt(NOW.minusMinutes(30), NOW.plusMinutes(90), 10, 5);
        reserveWith(",\"lateEntryAccepted\":true")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5027));
        verify(partnerClient, never()).reserve(any(), any(), any(), any());
        /*60% free is enough*/
        showtimeAt(NOW.minusMinutes(30), NOW.plusMinutes(90), 10, 6);
        reserveWith(",\"lateEntryAccepted\":true").andExpect(status().isCreated());
    }

    @Test
    public void saleBeforeTheStartNeedsNoAcceptanceNorFreeRoom() throws Exception {
        showtimeAt(NOW.plusMinutes(5), NOW.plusMinutes(125), 10, 2);
        reserveWith("")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lateEntryAcceptedAt").doesNotExist());
    }

    @Test
    public void payingAfterTheStartNeedsTheAcceptance() throws Exception {
        showtimeAt(NOW.plusMinutes(5), NOW.plusMinutes(125), 10, 2);
        chooseAndConfirm();
        when(partnerClient.requestCharge(any(), any(), any(), any(), any())).thenReturn(pendingCharge(ChargeMethod.PIX));
        at(NOW.plusMinutes(6));

        mvc.perform(post(API + "/orders/" + uuid(3) + "/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"PIX\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5026));
        verify(partnerClient, never()).requestCharge(any(), any(), any(), any(), any());

        mvc.perform(post(API + "/orders/" + uuid(3) + "/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"PIX\",\"lateEntryAccepted\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.lateEntryAcceptedAt").value("2026-12-03T12:06:00"));
        verify(partnerClient).requestCharge(PARTNER, ReservationCode.of("abc"), Money.of("48"), ChargeMethod.PIX,
                EXPIRES);
    }

    private void paidOrder() throws Exception {
        chooseAndConfirm();
        when(partnerClient.requestCharge(any(), any(), any(), any(), any()))
                .thenReturn(pendingCharge(ChargeMethod.CREDIT_CARD));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);
        mvc.perform(post(API + "/orders/" + uuid(3) + "/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CREDIT_CARD\"}")).andExpect(status().isOk());
        chargeEvent("e1", "CHARGE_PAID", PAID_DATA + ",\"invoiceNumber\":\"NFP-1A2B3C4D\"").andExpect(status().isOk());
        mvc.perform(get(API + "/orders/" + uuid(3)))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidConfirmedAt").value("2026-12-03T12:00:00"));
    }

    @Test
    public void customerCancelsAPaidOrderWithinTheWindow() throws Exception {
        paidOrder();
        when(partnerClient.refundCharge(PARTNER, ReservationCode.of("abc")))
                .thenReturn(new PartnerCharge(ChargeId.of("c-1"), PartnerCharge.Status.REFUNDED, ChargeMethod.CREDIT_CARD,
                        null, null, null, "TX-1", NOW, null));
        at(NOW.plusMinutes(14));

        mvc.perform(post(API + "/orders/" + uuid(3) + "/cancel"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
        cancelWith("{\"reason\":\"OTHER\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(5000));
        cancelWith("{\"reason\":\"BORED\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(5000));
        verify(partnerClient, never()).refundCharge(any(), any());

        cancelWith("{\"reason\":\"CHANGE_OF_PLANS\",\"comment\":\" Plans changed \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.cancelReason").value("CUSTOMER"))
                .andExpect(jsonPath("$.customerCancelReason").value("CHANGE_OF_PLANS"))
                .andExpect(jsonPath("$.customerCancelComment").value("Plans changed"))
                .andExpect(jsonPath("$.refundRequestedAt").value("2026-12-03T12:14:00"))
                .andExpect(jsonPath("$.refundedAt").value("2026-12-03T12:14:00"));
        verify(partnerClient).refundCharge(PARTNER, ReservationCode.of("abc"));
        verify(mailerClient).send(any(), eq("Compra cancelada - pedido " + uuid(3)), anyString());
        /*canceling again: the order is no longer PAID*/
        cancelWith("{\"reason\":\"CHANGE_OF_PLANS\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5007));
    }

    @Test
    public void paidOrderCannotBeCanceledAfterTheWindow() throws Exception {
        paidOrder();
        at(NOW.plusMinutes(15));
        cancelWith("{\"reason\":\"WRONG_SEATS\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5028));
        verify(partnerClient, never()).refundCharge(any(), any());
    }

    /*D3: the partner fails to refund: REFUNDED with the refund pending (retried by the reconciliation)*/
    @Test
    public void refundFailureLeavesTheRefundPending() throws Exception {
        paidOrder();
        when(partnerClient.refundCharge(any(), any())).thenThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL));
        cancelWith("{\"reason\":\"OTHER\",\"comment\":\"Cannot go\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refundRequestedAt").exists())
                .andExpect(jsonPath("$.refundedAt").doesNotExist());
    }
}
