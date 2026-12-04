package com.huntercodexs.archdemo.order.controller;

import com.huntercodexs.archdemo.order.client.*;
import com.huntercodexs.archdemo.order.config.error.ApiExceptionHandler;
import com.huntercodexs.archdemo.order.database.model.OrderEntity;
import com.huntercodexs.archdemo.order.database.repository.OrderRepository;
import com.huntercodexs.archdemo.order.domain.*;
import com.huntercodexs.archdemo.order.service.OrderService;
import com.huntercodexs.archdemo.order.service.OrderSettlement;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the checkout (spec 003): reserve -> ticket types -> confirm -> pay (card or PIX).
 * Real OrderService; clients and repository mocked (no database, no network).
 */
public class OrderFlowTest {

    private static final String API = "/huntercodexs/arch-demo/service-order/api";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);
    private static final LocalDateTime EXPIRES = NOW.plusMinutes(10);
    private static final PartnerId PARTNER = PartnerId.of(1L);
    private static final ShowtimeId SHOWTIME = ShowtimeId.of("1");
    private static final SeatSelection SEATS = SeatSelection.of(Arrays.asList("F7", "F8"));
    private static final String TICKETS = "{\"quantity\":2,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"INTEIRA\"},"
            + "{\"seat\":\"F8\",\"ticketType\":\"MEIA_ESTUDANTE\"}]}";

    private OrderService service;
    private OrderSettlement settlement;
    private OrderRepository repository;
    private PartnerIntegrationClient partnerClient;
    private PaymentClient paymentClient;
    private InvoiceClient invoiceClient;
    private MailerClient mailerClient;
    private final AtomicReference<OrderEntity> stored = new AtomicReference<>();
    private MockMvc mvc;

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        paymentClient = mock(PaymentClient.class);
        invoiceClient = mock(InvoiceClient.class);
        mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            if (order.getId() == null) {
                ReflectionTestUtils.setField(order, "id", 3L);
            }
            stored.set(order);
            return order;
        });
        when(repository.findById(3L)).thenAnswer(invocation -> Optional.ofNullable(stored.get()));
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
        ReflectionTestUtils.setField(settlement, "paymentClient", paymentClient);
        ReflectionTestUtils.setField(settlement, "invoiceClient", invoiceClient);
        ReflectionTestUtils.setField(settlement, "mailerClient", mailerClient);
        service = new OrderService();
        ReflectionTestUtils.setField(service, "repository", repository);
        ReflectionTestUtils.setField(service, "usersClient", mock(UsersClient.class));
        ReflectionTestUtils.setField(service, "partnerClient", partnerClient);
        ReflectionTestUtils.setField(service, "paymentClient", paymentClient);
        ReflectionTestUtils.setField(service, "settlement", settlement);
        at(NOW);
        OrderController controller = new OrderController();
        controller.service = service;
        mvc = MockMvcBuilders.standaloneSetup(controller)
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
                .content("{\"userId\":7,\"partnerId\":1,\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-03T12:10:00"))
                .andExpect(jsonPath("$.ticketTypes.length()").value(2))
                .andExpect(jsonPath("$.ticketTypes[1].price").value(16))
                .andExpect(jsonPath("$.total").doesNotExist());
    }

    private void chooseAndConfirm() throws Exception {
        reserve();
        mvc.perform(put(API + "/orders/3/tickets").contentType(MediaType.APPLICATION_JSON).content(TICKETS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(48))
                .andExpect(jsonPath("$.items[1].ticketType").value("MEIA_ESTUDANTE"));
        mvc.perform(post(API + "/orders/3/confirm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    public void cardCheckout() throws Exception {
        chooseAndConfirm();
        when(paymentClient.pay(eq(3L), eq(Money.of("48")), any(), eq(EXPIRES)))
                .thenReturn(PaymentResult.approved(PaymentId.of(11L)));
        when(invoiceClient.issue(eq(3L), eq(PARTNER), eq(Money.of("48")), any()))
                .thenReturn(InvoiceNumber.of("SIM-2026-ABCDEF12"));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);

        mvc.perform(post(API + "/orders/3/pay").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CREDIT_CARD\",\"cardToken\":\"tok_visa\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.tickets.length()").value(2))
                .andExpect(jsonPath("$.ticketsSent").value(true));
        verify(partnerClient).confirm(PARTNER, ReservationCode.of("abc"));
    }

    @Test
    public void pixCheckout() throws Exception {
        chooseAndConfirm();
        when(paymentClient.pay(eq(3L), eq(Money.of("48")), any(), eq(EXPIRES)))
                .thenReturn(PaymentResult.pending(PaymentId.of(12L), "qr-code", EXPIRES));

        mvc.perform(post(API + "/orders/3/pay").contentType(MediaType.APPLICATION_JSON).content("{\"method\":\"PIX\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                .andExpect(jsonPath("$.pix.qrCode").value("qr-code"))
                .andExpect(jsonPath("$.pix.expiresAt").value("2026-12-03T12:10:00"));
        mvc.perform(post(API + "/orders/3/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5007));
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
        mvc.perform(post(API + "/orders/3/pay").contentType(MediaType.APPLICATION_JSON).content("{\"method\":\"PIX\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5010));
        mvc.perform(post(API + "/orders/3/confirm"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(5014));
        mvc.perform(put(API + "/orders/3/tickets").contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":3,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"INTEIRA\"}]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(5016));
        mvc.perform(put(API + "/orders/3/tickets").contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":2,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"INTEIRA\"},"
                        + "{\"seat\":\"F8\",\"ticketType\":\"MEIA_IDOSO\"}]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(5015));
        mvc.perform(put(API + "/orders/3/tickets").contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":2,\"items\":[{\"seat\":\"F7\",\"ticketType\":\"meia idoso\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
    }

    @Test
    public void confirmedOrderIsNotEditable() throws Exception {
        chooseAndConfirm();
        mvc.perform(put(API + "/orders/3/tickets").contentType(MediaType.APPLICATION_JSON).content(TICKETS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5019));
    }

    @Test
    public void expiredReservationCancelsTheOrder() throws Exception {
        reserve();
        at(EXPIRES);
        mvc.perform(put(API + "/orders/3/tickets").contentType(MediaType.APPLICATION_JSON).content(TICKETS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(5013));
        mvc.perform(get(API + "/orders/3"))
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.cancelReason").value("EXPIRED"));
        verify(partnerClient).release(PARTNER, ReservationCode.of("abc"));
    }

    @Test
    public void invalidIdempotencyKey() throws Exception {
        mvc.perform(post(API + "/orders").header("Idempotency-Key", "a b").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":7,\"partnerId\":1,\"showtimeId\":\"1\",\"seats\":[\"F7\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
    }

    /* ---------- spec 015: logged customer (X-Customer-Id, set by the router) ---------- */

    private static final String CUSTOMER = "X-Customer-Id";
    private static final String ORDER_BODY_NO_USER = "{\"partnerId\":1,\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}";

    private void customerReserves(String customer) throws Exception {
        mvc.perform(post(API + "/orders").header(CUSTOMER, customer).contentType(MediaType.APPLICATION_JSON)
                .content(ORDER_BODY_NO_USER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(Integer.valueOf(customer)))
                .andExpect(jsonPath("$.status").value("RESERVED"));
    }

    @Test
    public void customerBuysForItself() throws Exception {
        customerReserves("7");
        mvc.perform(put(API + "/orders/3/tickets").header(CUSTOMER, "7").contentType(MediaType.APPLICATION_JSON)
                .content(TICKETS))
                .andExpect(status().isOk());
        mvc.perform(post(API + "/orders/3/confirm").header(CUSTOMER, "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        mvc.perform(get(API + "/orders/3").header(CUSTOMER, "7"))
                .andExpect(status().isOk());
    }

    @Test
    public void customerMaySendItsOwnUserIdButNoOther() throws Exception {
        mvc.perform(post(API + "/orders").header(CUSTOMER, "7").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":8,\"partnerId\":1,\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(5021));
        verify(partnerClient, never()).reserve(any(), any(), any(), any());

        mvc.perform(post(API + "/orders").header(CUSTOMER, "7").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":7,\"partnerId\":1,\"showtimeId\":\"1\",\"seats\":[\"F7\",\"F8\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(7));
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
        customerReserves("7");
        mvc.perform(get(API + "/orders/3").header(CUSTOMER, "8"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(put(API + "/orders/3/tickets").header(CUSTOMER, "8").contentType(MediaType.APPLICATION_JSON)
                .content(TICKETS))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(post(API + "/orders/3/confirm").header(CUSTOMER, "8"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(post(API + "/orders/3/pay").header(CUSTOMER, "8").contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"PIX\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        mvc.perform(post(API + "/orders/3/cancel").header(CUSTOMER, "8"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value(5001));
        verify(partnerClient, never()).release(any(), any());
        verifyZeroInteractions(paymentClient);

        /*the operator (no header) still reaches every order*/
        mvc.perform(get(API + "/orders/3")).andExpect(status().isOk());
    }

    @Test
    public void customerListsOnlyItsOrders() throws Exception {
        customerReserves("7");
        when(repository.findByUserIdOrderByIdAsc(UserId.of(7L))).thenReturn(Collections.singletonList(stored.get()));
        mvc.perform(get(API + "/orders").param("userId", "9").header(CUSTOMER, "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(7));
        verify(repository).findByUserIdOrderByIdAsc(UserId.of(7L));
        verify(repository, never()).findByUserIdOrderByIdAsc(UserId.of(9L));
        verify(repository, never()).findAllByOrderByIdAsc();
    }

    @Test
    public void malformedCustomerHeader() throws Exception {
        mvc.perform(get(API + "/orders").header(CUSTOMER, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(5000));
    }
}
