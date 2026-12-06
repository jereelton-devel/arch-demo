package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.client.*;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.database.model.OrderEntity;
import com.huntercodexs.cinegate.order.database.repository.OrderRepository;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.dto.OrderPaymentRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderRequestDto;
import com.huntercodexs.cinegate.order.dto.OrderResponseDto;
import com.huntercodexs.cinegate.order.dto.OrderTicketsRequestDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class OrderServiceTest {

    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 12, 0);
    static final LocalDateTime EXPIRES = NOW.plusMinutes(10);
    private static final PartnerId PARTNER = PartnerId.of(uuid(1));
    private static final ShowtimeId SHOWTIME = ShowtimeId.of("1");
    private static final SeatSelection SEATS = SeatSelection.of(Arrays.asList("F7", "F8"));
    private static final ReservationCode CODE = ReservationCode.of("abc");

    private OrderService service;
    private OrderSettlement settlement;
    private OrderRepository repository;
    private UsersClient usersClient;
    private PartnerIntegrationClient partnerClient;
    private PaymentClient paymentClient;
    private InvoiceClient invoiceClient;
    private MailerClient mailerClient;

    static Showtime showtime(String... reservedSeats) {
        Set<SeatCode> reserved = new HashSet<>();
        for (String seat : reservedSeats) {
            reserved.add(SeatCode.of(seat));
        }
        return new Showtime(SHOWTIME, "Filme", LocalDateTime.of(2026, 12, 4, 19, 0), Money.of("32"),
                Arrays.asList(new TicketType(TicketTypeCode.of("INTEIRA"), "Inteira", Money.of("32")),
                        new TicketType(TicketTypeCode.of("MEIA_ESTUDANTE"), "Meia-entrada estudante", Money.of("16"))),
                reserved);
    }

    @Before
    public void setUp() {
        repository = mock(OrderRepository.class);
        usersClient = mock(UsersClient.class);
        partnerClient = mock(PartnerIntegrationClient.class);
        paymentClient = mock(PaymentClient.class);
        invoiceClient = mock(InvoiceClient.class);
        mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.findByOrderKey(any())).thenReturn(Optional.empty());
        when(partnerClient.showtime(PARTNER, SHOWTIME)).thenReturn(showtime("F7", "F8"));
        when(partnerClient.reserve(eq(PARTNER), eq(SHOWTIME), eq(SEATS), any()))
                .thenReturn(new Reservation(CODE, SEATS, EXPIRES));
        settlement = settlement(repository, partnerClient, paymentClient, invoiceClient, mailerClient);
        service = new OrderService();
        service.repository = repository;
        service.usersClient = usersClient;
        service.partnerClient = partnerClient;
        service.paymentClient = paymentClient;
        service.settlement = settlement;
        at(NOW);
    }

    static OrderSettlement settlement(OrderRepository repository, PartnerIntegrationClient partnerClient,
                                      PaymentClient paymentClient, InvoiceClient invoiceClient, MailerClient mailerClient) {
        OrderSettlement settlement = new OrderSettlement();
        settlement.repository = repository;
        settlement.partnerClient = partnerClient;
        settlement.paymentClient = paymentClient;
        settlement.invoiceClient = invoiceClient;
        settlement.mailerClient = mailerClient;
        settlement.usersClient = mock(UsersClient.class);
        return settlement;
    }

    private void at(LocalDateTime time) {
        settlement.clock = Clock.fixed(time.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    static OrderRequestDto request() {
        OrderRequestDto request = new OrderRequestDto();
        request.setUserId(uuid(7));
        request.setPartnerId(uuid(1));
        request.setShowtimeId("1");
        request.setSeats(Arrays.asList("f7", "F8"));
        return request;
    }

    static OrderTicketsRequestDto tickets(int quantity, String... seatAndType) {
        OrderTicketsRequestDto request = new OrderTicketsRequestDto();
        request.setQuantity(quantity);
        List<OrderTicketsRequestDto.Item> items = new ArrayList<>();
        for (int i = 0; i < seatAndType.length; i += 2) {
            OrderTicketsRequestDto.Item item = new OrderTicketsRequestDto.Item();
            item.setSeat(seatAndType[i]);
            item.setTicketType(seatAndType[i + 1]);
            items.add(item);
        }
        request.setItems(items);
        return request;
    }

    private OrderEntity reservedOrder() {
        OrderEntity order = OrderEntity.reserve(UserId.of(uuid(7)), PARTNER, showtime("F7", "F8"),
                new Reservation(CODE, SEATS, EXPIRES), OrderKey.of("key-1"), NOW);
        ReflectionTestUtils.setField(order, "id", 3L);
        ReflectionTestUtils.setField(order, "publicId", uuid(3));
        when(repository.findByPublicId(uuid(3))).thenReturn(Optional.of(order));
        return order;
    }

    private OrderEntity confirmedOrder() {
        OrderEntity order = reservedOrder();
        order.chooseTickets(2, Arrays.asList(new ItemChoice(SeatCode.of("F7"), TicketTypeCode.of("INTEIRA")),
                new ItemChoice(SeatCode.of("F8"), TicketTypeCode.of("MEIA_ESTUDANTE"))), NOW);
        order.confirm(NOW);
        return order;
    }

    private static OrderPaymentRequestDto card(String token) {
        OrderPaymentRequestDto payment = new OrderPaymentRequestDto();
        payment.setMethod("CREDIT_CARD");
        payment.setCardToken(token);
        return payment;
    }

    private static OrderPaymentRequestDto pix() {
        OrderPaymentRequestDto payment = new OrderPaymentRequestDto();
        payment.setMethod("PIX");
        return payment;
    }

    /* ---------- create ---------- */

    @Test
    public void createReservesTheSeatsWithTheOrderKey() {
        OrderResponseDto order = service.create(request(), "key-1");

        verify(usersClient).ensureUserExists(UserId.of(uuid(7)));
        verify(partnerClient).reserve(PARTNER, SHOWTIME, SEATS, OrderKey.of("key-1"));
        assertEquals("RESERVED", order.getStatus());
        assertEquals(Arrays.asList("F7", "F8"), order.getSeats());
        assertNull(order.getTotal());
        assertEquals(EXPIRES, order.getExpiresAt());
        assertEquals(2, order.getTicketTypes().size());
        assertEquals("abc", order.getReservationCode());
    }

    @Test
    public void createWithoutKeyGeneratesOne() {
        service.create(request(), null);
        verify(repository, never()).findByOrderKey(any());
        verify(partnerClient).reserve(eq(PARTNER), eq(SHOWTIME), eq(SEATS), any(OrderKey.class));
    }

    @Test
    public void repeatedKeyReturnsTheSameOrderWithoutReservingAgain() {
        OrderEntity existing = reservedOrder();
        when(repository.findByOrderKey(OrderKey.of("key-1"))).thenReturn(Optional.of(existing));

        assertEquals(uuid(3), service.create(request(), "key-1").getId());
        verifyZeroInteractions(usersClient);
        verify(partnerClient, never()).reserve(any(), any(), any(), any());
    }

    @Test
    public void keyOfAnotherOrderIsRejected() {
        OrderEntity existing = reservedOrder();
        when(repository.findByOrderKey(OrderKey.of("key-1"))).thenReturn(Optional.of(existing));
        OrderRequestDto other = request();
        other.setSeats(Collections.singletonList("A1"));

        assertError(5000, () -> service.create(other, "key-1"));
    }

    @Test
    public void concurrentSameKeyReturnsTheStoredOrder() {
        OrderEntity stored = reservedOrder();
        when(repository.save(any(OrderEntity.class))).thenThrow(new DataIntegrityViolationException("uk"));
        when(repository.findByOrderKey(OrderKey.of("key-1"))).thenReturn(Optional.empty(), Optional.of(stored));

        assertEquals(uuid(3), service.create(request(), "key-1").getId());
    }

    @Test
    public void invalidKey() {
        try {
            service.create(request(), "key with space");
            fail();
        } catch (IllegalArgumentException expected) {
            verifyZeroInteractions(partnerClient);
        }
    }

    @Test
    public void unknownUserStopsBeforeReserving() {
        doThrow(new ApiException(ApiError.USER_NOT_FOUND)).when(usersClient).ensureUserExists(UserId.of(uuid(7)));
        assertError(5002, () -> service.create(request(), null));
        verify(partnerClient, never()).reserve(any(), any(), any(), any());
        verify(repository, never()).save(any());
    }

    @Test
    public void unavailableSeatIsNotSaved() {
        when(partnerClient.reserve(eq(PARTNER), eq(SHOWTIME), eq(SEATS), any()))
                .thenThrow(new ApiException(ApiError.SEAT_UNAVAILABLE));
        assertError(5006, () -> service.create(request(), null));
        verify(repository, never()).save(any());
    }

    /* ---------- tickets and confirm ---------- */

    @Test
    public void ticketTypesComputeTheTotal() {
        reservedOrder();
        OrderResponseDto order = service.chooseTickets(uuid(3), tickets(2, "F7", "INTEIRA", "F8", "MEIA_ESTUDANTE"));
        assertEquals(new BigDecimal("48.00"), order.getTotal());
        assertEquals("MEIA_ESTUDANTE", order.getItems().get(1).getTicketType());
    }

    @Test
    public void ticketErrors() {
        reservedOrder();
        assertError(5016, () -> service.chooseTickets(uuid(3), tickets(1, "F7", "INTEIRA")));
        assertError(5015, () -> service.chooseTickets(uuid(3), tickets(2, "F7", "INTEIRA", "F8", "MEIA_IDOSO")));
    }

    @Test
    public void confirmChecksTheReservationInThePartner() {
        reservedOrder();
        service.chooseTickets(uuid(3), tickets(2, "F7", "INTEIRA", "F8", "INTEIRA"));
        OrderResponseDto order = service.confirm(uuid(3));
        assertEquals("CONFIRMED", order.getStatus());
        assertEquals(NOW, order.getConfirmedAt());

        /*repeated: nothing changes and the partner is not asked again*/
        assertEquals("CONFIRMED", service.confirm(uuid(3)).getStatus());
        verify(partnerClient, times(1)).showtime(PARTNER, SHOWTIME);
    }

    @Test
    public void confirmWithoutTicketTypes() {
        reservedOrder();
        assertError(5014, () -> service.confirm(uuid(3)));
        verify(partnerClient, never()).showtime(any(), any());
    }

    @Test
    public void lostSeatsInThePartnerExpireTheOrder() {
        OrderEntity order = reservedOrder();
        service.chooseTickets(uuid(3), tickets(2, "F7", "INTEIRA", "F8", "INTEIRA"));
        when(partnerClient.showtime(PARTNER, SHOWTIME)).thenReturn(showtime("F7"));

        assertError(5013, () -> service.confirm(uuid(3)));
        assertEquals(OrderStatus.CANCELED, order.getStatus());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        verify(partnerClient).release(PARTNER, CODE);
    }

    @Test
    public void expiredReservationCancelsTheOrderEvenIfTheReleaseFails() {
        OrderEntity order = reservedOrder();
        doThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL)).when(partnerClient).release(PARTNER, CODE);
        at(EXPIRES);

        assertError(5013, () -> service.chooseTickets(uuid(3), tickets(2, "F7", "INTEIRA", "F8", "INTEIRA")));
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        verify(repository).save(order);
    }

    @Test
    public void confirmedOrderCannotChangeTicketTypes() {
        confirmedOrder();
        assertError(5019, () -> service.chooseTickets(uuid(3), tickets(2, "F7", "INTEIRA", "F8", "INTEIRA")));
    }

    /* ---------- cancel ---------- */

    @Test
    public void cancelReleasesTheSeats() {
        confirmedOrder();
        assertEquals("CANCELED", service.cancel(uuid(3)).getStatus());
        verify(partnerClient).release(PARTNER, CODE);
    }

    @Test
    public void canceledOrderIsNotReleasedAgain() {
        OrderEntity order = mock(OrderEntity.class);
        doThrow(new ApiException(ApiError.ORDER_NOT_CANCELABLE)).when(order).cancel(any());
        when(repository.findByPublicId(uuid(3))).thenReturn(Optional.of(order));

        assertError(5007, () -> service.cancel(uuid(3)));
        verify(partnerClient, never()).release(any(), any());
    }

    @Test
    public void unknownOrder() {
        when(repository.findByPublicId(uuid(9))).thenReturn(Optional.empty());
        assertError(5001, () -> service.get(uuid(9)));
    }

    /* ---------- pay ---------- */

    @Test
    public void approvedPaymentConfirmsSeatsIssuesInvoiceAndSendsTickets() {
        confirmedOrder();
        OrderPaymentRequestDto payment = card("tok_visa");
        when(paymentClient.pay(uuid(3), Money.of("48"), payment, EXPIRES)).thenReturn(PaymentResult.approved(PaymentId.of(uuid(11))));
        when(invoiceClient.issue(eq(uuid(3)), eq(PARTNER), eq(Money.of("48")), any(), isNull()))
                .thenReturn(InvoiceNumber.of("SIM-2026-ABCDEF12"));
        when(mailerClient.send(eq(UserId.of(uuid(7))), any(), any())).thenReturn(true);

        OrderResponseDto order = service.pay(uuid(3), payment);

        verify(partnerClient).confirm(PARTNER, CODE);
        verify(partnerClient, never()).release(any(), any());
        assertEquals("PAID", order.getStatus());
        assertEquals(uuid(11), order.getPaymentId());
        assertEquals("SIM-2026-ABCDEF12", order.getInvoiceNumber());
        assertEquals(2, order.getTickets().size());
        assertTrue(order.isTicketsSent());
    }

    @Test
    public void pixLeavesTheOrderWaitingWithTheQrCode() {
        confirmedOrder();
        when(paymentClient.pay(eq(uuid(3)), eq(Money.of("48")), any(), eq(EXPIRES)))
                .thenReturn(PaymentResult.pending(PaymentId.of(uuid(13)), "qr-code", EXPIRES));

        OrderResponseDto order = service.pay(uuid(3), pix());

        assertEquals("PAYMENT_PENDING", order.getStatus());
        assertEquals("qr-code", order.getPix().getQrCode());
        assertEquals(EXPIRES, order.getPix().getExpiresAt());
        verify(partnerClient, never()).confirm(any(), any());
        verify(partnerClient, never()).release(any(), any());
        verifyZeroInteractions(invoiceClient, mailerClient);
        assertError(5007, () -> service.cancel(uuid(3)));
    }

    @Test
    public void mailerFailureKeepsThePaidOrder() {
        confirmedOrder();
        when(paymentClient.pay(eq(uuid(3)), any(), any(), any())).thenReturn(PaymentResult.approved(PaymentId.of(uuid(11))));
        when(invoiceClient.issue(eq(uuid(3)), any(), any(), any(), isNull())).thenReturn(InvoiceNumber.of("SIM-2026-ABCDEF12"));
        when(mailerClient.send(any(), any(), any())).thenReturn(false);

        OrderResponseDto order = service.pay(uuid(3), card("tok_visa"));

        assertEquals("PAID", order.getStatus());
        assertFalse(order.isTicketsSent());
    }

    @Test
    public void seatsLostAfterTheCardPaymentAreRefunded() {
        OrderEntity order = confirmedOrder();
        when(paymentClient.pay(eq(uuid(3)), any(), any(), any())).thenReturn(PaymentResult.approved(PaymentId.of(uuid(11))));
        doThrow(new ApiException(ApiError.RESERVATION_EXPIRED)).when(partnerClient).confirm(PARTNER, CODE);

        assertError(5018, () -> service.pay(uuid(3), card("tok_visa")));

        verify(paymentClient).refund(PaymentId.of(uuid(11)));
        verify(mailerClient).send(eq(UserId.of(uuid(7))), eq("Pedido " + uuid(3) + " cancelado"), any());
        verifyZeroInteractions(invoiceClient);
        assertEquals(OrderStatus.CANCELED, order.getStatus());
        assertEquals(CancelReason.RESERVATION_LOST, order.getCancelReason());
        assertNotNull(order.getRefundedAt());
    }

    @Test
    public void cardDoesNotWaitForAnUnreachablePartner() {
        OrderEntity order = confirmedOrder();
        when(paymentClient.pay(eq(uuid(3)), any(), any(), any())).thenReturn(PaymentResult.approved(PaymentId.of(uuid(11))));
        doThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL)).when(partnerClient).confirm(PARTNER, CODE);
        doThrow(new ApiException(ApiError.PAYMENT_SERVICE_FAIL)).when(paymentClient).refund(PaymentId.of(uuid(11)));

        assertError(5018, () -> service.pay(uuid(3), card("tok_visa")));

        assertEquals(CancelReason.RESERVATION_LOST, order.getCancelReason());
        assertTrue("refund retried by the reconciliation", order.isRefundPending());
    }

    /*spec 022: after a communication failure the partner may still confirm later; releasing makes it fail*/
    @Test
    public void lostReservationIsReleasedInThePartner() {
        confirmedOrder();
        when(paymentClient.pay(eq(uuid(3)), any(), any(), any())).thenReturn(PaymentResult.approved(PaymentId.of(uuid(11))));
        doThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL)).when(partnerClient).confirm(PARTNER, CODE);

        assertError(5018, () -> service.pay(uuid(3), card("tok_visa")));

        verify(partnerClient).release(PARTNER, CODE);
        verify(paymentClient).refund(PaymentId.of(uuid(11)));
    }

    @Test
    public void releaseFailureDoesNotStopTheCompensation() {
        OrderEntity order = confirmedOrder();
        when(paymentClient.pay(eq(uuid(3)), any(), any(), any())).thenReturn(PaymentResult.approved(PaymentId.of(uuid(11))));
        doThrow(new ApiException(ApiError.RESERVATION_EXPIRED)).when(partnerClient).confirm(PARTNER, CODE);
        doThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL)).when(partnerClient).release(PARTNER, CODE);

        assertError(5018, () -> service.pay(uuid(3), card("tok_visa")));

        assertEquals(CancelReason.RESERVATION_LOST, order.getCancelReason());
        assertNotNull(order.getRefundedAt());
    }

    @Test
    public void refusedPaymentReleasesSeatsAndCancels() {
        confirmedOrder();
        when(paymentClient.pay(eq(uuid(3)), any(), any(), any()))
                .thenReturn(PaymentResult.refused(PaymentId.of(uuid(12)), "card declined"));

        OrderResponseDto order = service.pay(uuid(3), card("tok_declined"));

        verify(partnerClient).release(PARTNER, CODE);
        verify(partnerClient, never()).confirm(any(), any());
        verifyZeroInteractions(invoiceClient, mailerClient);
        assertEquals("CANCELED", order.getStatus());
        assertEquals("PAYMENT_REFUSED", order.getCancelReason());
        assertTrue(order.getTickets().isEmpty());
    }

    @Test
    public void onlyConfirmedOrdersArePaid() {
        reservedOrder();
        assertError(5010, () -> service.pay(uuid(3), card("tok_visa")));
        verifyZeroInteractions(paymentClient);
    }

    @Test
    public void expiredOrderIsNotCharged() {
        OrderEntity order = confirmedOrder();
        at(EXPIRES.plusSeconds(1));
        assertError(5013, () -> service.pay(uuid(3), card("tok_visa")));
        verifyZeroInteractions(paymentClient);
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
    }

    @Test
    public void ticketsMessageListsEverySeatWithItsType() {
        OrderEntity order = confirmedOrder();
        order.markPaid(PaymentId.of(uuid(1)), NOW);
        String message = OrderSettlement.ticketsMessage(order);
        assertTrue(message.contains("assento F7 (Inteira): TKT-"));
        assertTrue(message.contains("assento F8 (Meia-entrada estudante): TKT-"));
        assertTrue(message.contains("R$ 48.00"));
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
