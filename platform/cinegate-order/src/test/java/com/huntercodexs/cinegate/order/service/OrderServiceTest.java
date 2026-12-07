package com.huntercodexs.cinegate.order.service;

import com.huntercodexs.cinegate.order.OrderFixtures;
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
        mailerClient = mock(MailerClient.class);
        when(repository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.findByOrderKey(any())).thenReturn(Optional.empty());
        when(partnerClient.showtime(PARTNER, SHOWTIME)).thenReturn(showtime("F7", "F8"));
        when(partnerClient.reserve(eq(PARTNER), eq(SHOWTIME), eq(SEATS), any()))
                .thenReturn(new Reservation(CODE, SEATS, EXPIRES));
        settlement = settlement(repository, partnerClient, mailerClient);
        service = new OrderService();
        service.repository = repository;
        service.usersClient = usersClient;
        service.partnerClient = partnerClient;
        service.settlement = settlement;
        service.rules = new SalesRules();
        service.events = new OrderEventService();
        service.events.repository = repository;
        service.events.settlement = settlement;
        service.events.mailerClient = mailerClient;
        at(NOW);
    }

    static OrderSettlement settlement(OrderRepository repository, PartnerIntegrationClient partnerClient,
                                      MailerClient mailerClient) {
        OrderSettlement settlement = new OrderSettlement();
        settlement.repository = repository;
        settlement.partnerClient = partnerClient;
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

    private static OrderPaymentRequestDto card() {
        OrderPaymentRequestDto payment = new OrderPaymentRequestDto();
        payment.setMethod("CREDIT_CARD");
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

    /* ---------- pay: the charge is asked to the partner (spec 026) ---------- */

    private static PartnerCharge pendingCharge(ChargeMethod method) {
        return new PartnerCharge(ChargeId.of("c-1"), PartnerCharge.Status.PENDING, method,
                method == ChargeMethod.CREDIT_CARD ? "http://partner/checkout/c-1/pay" : null,
                method == ChargeMethod.PIX ? "PIX-PARTNER-SIM|c-1|48.00" : null, EXPIRES, null, null, null);
    }

    @Test
    public void cardChargeLeavesTheOrderWaitingWithThePartnerCheckout() {
        confirmedOrder();
        when(partnerClient.requestCharge(PARTNER, CODE, Money.of("48"), ChargeMethod.CREDIT_CARD, EXPIRES))
                .thenReturn(pendingCharge(ChargeMethod.CREDIT_CARD));

        OrderResponseDto order = service.pay(uuid(3), card());

        assertEquals("PAYMENT_PENDING", order.getStatus());
        assertEquals("CREDIT_CARD", order.getCharge().getMethod());
        assertEquals("http://partner/checkout/c-1/pay", order.getCharge().getCheckoutUrl());
        assertNull(order.getCharge().getPixQrCode());
        assertEquals(EXPIRES, order.getCharge().getExpiresAt());
        assertNull(order.getPayment());
        verify(partnerClient, never()).release(any(), any());
        verifyZeroInteractions(mailerClient);
        assertError(5007, () -> service.cancel(uuid(3)));
    }

    @Test
    public void pixChargeAndTheSameChargeWhenAskedAgain() {
        confirmedOrder();
        when(partnerClient.requestCharge(eq(PARTNER), eq(CODE), eq(Money.of("48")), eq(ChargeMethod.PIX), eq(EXPIRES)))
                .thenReturn(pendingCharge(ChargeMethod.PIX));

        assertEquals("PIX-PARTNER-SIM|c-1|48.00", service.pay(uuid(3), pix()).getCharge().getPixQrCode());
        OrderResponseDto again = service.pay(uuid(3), card());

        assertEquals("D8: the same charge", "PIX", again.getCharge().getMethod());
        verify(partnerClient, times(1)).requestCharge(any(), any(), any(), any(), any());
    }

    @Test
    public void chargeAlreadyPaidInThePartnerIsAppliedAtOnce() {
        OrderEntity order = confirmedOrder();
        when(partnerClient.requestCharge(any(), any(), any(), any(), any()))
                .thenReturn(OrderFixtures.charge(PartnerCharge.Status.PAID));
        when(mailerClient.send(any(), any(), any())).thenReturn(true);

        OrderResponseDto response = service.pay(uuid(3), pix());

        assertEquals("PAID", response.getStatus());
        assertEquals("TX-1", response.getPayment().getTransactionId());
        assertEquals(new BigDecimal("48.00"), response.getPayment().getAmount());
        assertEquals(2, order.getTickets().size());
    }

    @Test
    public void reservationNoLongerChargeableCancelsTheOrder() {
        OrderEntity order = confirmedOrder();
        when(partnerClient.requestCharge(any(), any(), any(), any(), any()))
                .thenThrow(new ApiException(ApiError.RESERVATION_EXPIRED));

        assertError(5013, () -> service.pay(uuid(3), pix()));

        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
        verify(partnerClient).release(PARTNER, CODE);
    }

    @Test
    public void partnerUnreachableKeepsTheOrderConfirmed() {
        OrderEntity order = confirmedOrder();
        when(partnerClient.requestCharge(any(), any(), any(), any(), any()))
                .thenThrow(new ApiException(ApiError.PARTNER_INTEGRATION_FAIL));

        assertError(5009, () -> service.pay(uuid(3), pix()));

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
    }

    @Test
    public void onlyConfirmedOrdersArePaid() {
        reservedOrder();
        assertError(5010, () -> service.pay(uuid(3), card()));
        verify(partnerClient, never()).requestCharge(any(), any(), any(), any(), any());
    }

    @Test
    public void expiredOrderIsNotCharged() {
        OrderEntity order = confirmedOrder();
        at(EXPIRES.plusSeconds(1));
        assertError(5013, () -> service.pay(uuid(3), card()));
        verify(partnerClient, never()).requestCharge(any(), any(), any(), any(), any());
        assertEquals(CancelReason.EXPIRED, order.getCancelReason());
    }

    @Test
    public void ticketsMessageListsEverySeatWithItsType() {
        OrderEntity order = confirmedOrder();
        order.awaitCharge(OrderFixtures.charge(PartnerCharge.Status.PENDING), NOW);
        order.markPaid(OrderFixtures.charge(PartnerCharge.Status.PAID), NOW);
        String message = OrderSettlement.ticketsMessage(order);
        assertFalse("no invoice of the partner yet", message.contains("Nota:"));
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
