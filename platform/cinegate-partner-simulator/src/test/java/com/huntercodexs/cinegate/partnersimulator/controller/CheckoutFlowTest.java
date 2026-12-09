package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnersimulator.config.security.ApiKeyInterceptor;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultInterceptor;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultRegistry;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationStatus;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import com.huntercodexs.cinegate.partnersimulator.event.WebhookSigner;
import com.huntercodexs.cinegate.partnersimulator.service.ChargeService;
import com.huntercodexs.cinegate.partnersimulator.service.CheckoutService;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import com.jayway.jsonpath.JsonPath;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the public partner checkout (spec 034): card checkout page, PIX looked up and settled by the bank of
 * the payer (spec 042, signed notice), without X-Api-Key, with the real CheckoutService and ChargeService and
 * in-memory repositories.
 */
public class CheckoutFlowTest {

    private static final String API = "/partner-simulator/api";
    private static final String CHECKOUT = "/partner-simulator/checkout";
    private static final String PIX_PREFIX = "/partner-simulator/pix";
    private static final String BANK_SECRET = "test-bank-secret";
    private static final String KEY = "test-api-key";
    private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
    private static final String CARD = "{\"amount\":50.00,\"method\":\"CREDIT_CARD\"}";
    private static final String PIX = "{\"amount\":50.00,\"method\":\"PIX\"}";

    private MockMvc mvc;
    private ReservationEntity reservation;
    private PartnerEvents events;
    private ChargeService charges;
    private CheckoutService checkout;
    private PixSettlementController pixController;
    private final AtomicReference<ChargeEntity> stored = new AtomicReference<>();

    @Before
    public void setUp() {
        LocalDateTime now = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);
        ShowtimeEntity showtime = ShowtimeEntity.create("Filme", "Sala 1", now.plusDays(1), Money.of("25"),
                RoomLayout.of(2, 2));
        ReflectionTestUtils.setField(showtime, "id", 1L);
        reservation = ReservationEntity.reserve(showtime, SeatSelection.of(Arrays.asList("A1", "A2")), now,
                now.plusMinutes(10), null);

        charges = new ChargeService();
        ReservationRepository reservations = mock(ReservationRepository.class);
        ChargeRepository chargeRepository = mock(ChargeRepository.class);
        events = mock(PartnerEvents.class);
        ReflectionTestUtils.setField(charges, "reservationRepository", reservations);
        ReflectionTestUtils.setField(charges, "chargeRepository", chargeRepository);
        ReflectionTestUtils.setField(charges, "events", events);
        ReflectionTestUtils.setField(charges, "checkoutBaseUrl", "http://localhost:4300/checkout");
        when(reservations.findByCode(any())).thenAnswer(call ->
                Optional.of(reservation).filter(r -> r.getCode().equals(call.getArgument(0))));
        when(chargeRepository.save(any())).thenAnswer(call -> {
            stored.set(call.getArgument(0));
            return call.getArgument(0);
        });
        when(chargeRepository.findByReservation(any())).thenAnswer(call -> Optional.ofNullable(stored.get()));
        when(chargeRepository.findByChargeId(any())).thenAnswer(call -> Optional.ofNullable(stored.get())
                .filter(charge -> charge.getChargeId().equals(call.getArgument(0))));

        checkout = new CheckoutService();
        ReflectionTestUtils.setField(checkout, "chargeRepository", chargeRepository);
        ReflectionTestUtils.setField(checkout, "charges", charges);
        clockAt(NOW);

        ReservationController reservationController = new ReservationController();
        reservationController.service = mock(ReservationService.class);
        reservationController.charges = charges;
        CheckoutController checkoutController = new CheckoutController();
        checkoutController.service = checkout;
        pixController = new PixSettlementController();
        pixController.service = checkout;
        pixController.bankSecret = BANK_SECRET;
        clockAt(NOW);

        mvc = MockMvcBuilders.standaloneSetup(reservationController, checkoutController, pixController)
                .addPlaceholderValue("api.prefix", API)
                .addPlaceholderValue("checkout.prefix", CHECKOUT)
                .addPlaceholderValue("pix.prefix", PIX_PREFIX)
                .addMappedInterceptors(new String[]{API + "/**"}, new ApiKeyInterceptor(KEY))
                .addMappedInterceptors(new String[]{API + "/**"}, new FaultInterceptor(new FaultRegistry(), API))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private void clockAt(Instant instant) {
        Clock clock = Clock.fixed(instant, ZoneOffset.UTC);
        ReflectionTestUtils.setField(charges, "clock", clock);
        ReflectionTestUtils.setField(checkout, "clock", clock);
        if (pixController != null) {
            pixController.clock = clock;
        }
    }

    /*the notice of the bank of the payer, signed now (or with the given timestamp and secret)*/
    private MockHttpServletRequestBuilder settlement(String body) {
        return settlement(body, String.valueOf(NOW.getEpochSecond()), BANK_SECRET);
    }

    private static MockHttpServletRequestBuilder settlement(String body, String timestamp, String secret) {
        return post(PIX_PREFIX + "/settlements").contentType(MediaType.APPLICATION_JSON).content(body)
                .header("X-Timestamp", timestamp)
                .header("X-Signature", WebhookSigner.sign(secret, timestamp, body.getBytes(StandardCharsets.UTF_8)));
    }

    private static String notice(String endToEndId, String pixCode, String amount) {
        return "{\"endToEndId\":\"" + endToEndId + "\",\"pixCode\":\"" + pixCode + "\",\"amount\":" + amount
                + ",\"paidAt\":\"2026-12-07T12:00:00\",\"payerBank\":\"Banco Demo\"}";
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    /*the platform asks the charge (with the API key); returns the response*/
    private String charge(String body) throws Exception {
        return mvc.perform(json(post(API + "/reservations/" + reservation.getCode().value() + "/charge"), body)
                        .header("X-Api-Key", KEY))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private static String card(String number) {
        return "{\"holder\":\"MARIA SILVA\",\"number\":\"" + number + "\",\"expiry\":\"12/30\",\"cvv\":\"123\"}";
    }

    private PartnerEvent lastEvent() {
        ArgumentCaptor<PartnerEvent> captor = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(events, atLeastOnce()).publishAfterCommit(captor.capture());
        return captor.getValue();
    }

    @Test
    public void checkoutUrlOpensTheCheckoutPageWithoutTheApiKey() throws Exception {
        String chargeId = JsonPath.read(charge(CARD), "$.chargeId");
        String checkoutUrl = JsonPath.read(charge(CARD), "$.checkoutUrl");
        assertEquals("http://localhost:4300/checkout/" + chargeId, checkoutUrl);

        mvc.perform(get(CHECKOUT + "/charges/" + chargeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chargeId").value(chargeId))
                .andExpect(jsonPath("$.partnerName").value("Cine Demo"))
                .andExpect(jsonPath("$.method").value("CREDIT_CARD"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amount").value(50.00))
                .andExpect(jsonPath("$.movieTitle").value("Filme"))
                .andExpect(jsonPath("$.room").value("Sala 1"))
                .andExpect(jsonPath("$.seats[0]").value("A1"))
                .andExpect(jsonPath("$.expiresAt[4]").value(10))
                /*the page is open to whoever has the link: no reservation code, no transaction*/
                .andExpect(jsonPath("$.reservationCode").doesNotExist())
                .andExpect(jsonPath("$.transactionId").doesNotExist());
        mvc.perform(get(CHECKOUT + "/charges/unknown-charge"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(9013));
    }

    @Test
    public void approvedTestCardSellsTheSeatsAndIssuesTheInvoice() throws Exception {
        String chargeId = JsonPath.read(charge(CARD), "$.chargeId");
        mvc.perform(json(post(CHECKOUT + "/charges/" + chargeId + "/card-payments"), card("4111 1111 1111 1111")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidAt").exists())
                .andExpect(jsonPath("$.invoiceNumber").exists())
                /*the card data never comes back*/
                .andExpect(content().string(not(containsString("4111"))))
                .andExpect(content().string(not(containsString("MARIA"))));
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertEquals(PartnerEventType.CHARGE_PAID, lastEvent().getType());

        mvc.perform(json(post(CHECKOUT + "/charges/" + chargeId + "/card-payments"), card("4111111111111111")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9017));
    }

    @Test
    public void refusedTestCardReleasesTheReservation() throws Exception {
        String chargeId = JsonPath.read(charge(CARD), "$.chargeId");
        mvc.perform(json(post(CHECKOUT + "/charges/" + chargeId + "/card-payments"), card("4000 0000 0000 0002")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUSED"));
        assertEquals(ReservationStatus.RELEASED, reservation.getStatus());
        assertEquals(PartnerEventType.CHARGE_REFUSED, lastEvent().getType());
    }

    @Test
    public void noInvoiceTestCardLeavesTheInvoiceForLater() throws Exception {
        String chargeId = JsonPath.read(charge(CARD), "$.chargeId");
        mvc.perform(json(post(CHECKOUT + "/charges/" + chargeId + "/card-payments"), card("4000000000000010")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.invoiceNumber").doesNotExist());
    }

    @Test
    public void invalidCardNamesTheFieldButNeverItsValue() throws Exception {
        String chargeId = JsonPath.read(charge(CARD), "$.chargeId");
        String path = CHECKOUT + "/charges/" + chargeId + "/card-payments";
        mvc.perform(json(post(path), card("4111 1111 1111 1112")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9019))
                .andExpect(jsonPath("$.message").value("Invalid card data [number]"));
        mvc.perform(json(post(path), "{\"holder\":\"MARIA SILVA\",\"number\":\"4111111111111111\",\"expiry\":\"11/26\","
                        + "\"cvv\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid card data [expiry]"));
        mvc.perform(json(post(path), "{\"holder\":\"MARIA SILVA\",\"number\":\"4111111111111111\",\"expiry\":\"12/30\","
                        + "\"cvv\":\"12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid card data [cvv]"));
        mvc.perform(json(post(path), "{\"number\":\"4111111111111111\",\"expiry\":\"12/30\",\"cvv\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid card data [holder]"));
        /*nothing was paid*/
        mvc.perform(get(CHECKOUT + "/charges/" + chargeId)).andExpect(jsonPath("$.status").value("PENDING"));
        verify(events, never()).publishAfterCommit(any());
    }

    @Test
    public void expiredChargeIsNotPaid() throws Exception {
        String chargeId = JsonPath.read(charge(CARD), "$.chargeId");
        clockAt(NOW.plusSeconds(600));
        mvc.perform(json(post(CHECKOUT + "/charges/" + chargeId + "/card-payments"), card("4111111111111111")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9016));
    }

    @Test
    public void eachChargeIsPaidWithItsOwnMethod() throws Exception {
        String pixId = JsonPath.read(charge(PIX), "$.chargeId");
        mvc.perform(json(post(CHECKOUT + "/charges/" + pixId + "/card-payments"), card("4111111111111111")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9020));
    }

    @Test
    public void pixFoundByTheCopyAndPasteCodeAndSettledByTheBank() throws Exception {
        String response = charge(PIX);
        String chargeId = JsonPath.read(response, "$.chargeId");
        String pixCode = JsonPath.read(response, "$.pixQrCode");

        mvc.perform(get(CHECKOUT + "/pix").param("code", pixCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chargeId").value(chargeId))
                .andExpect(jsonPath("$.partnerName").value("Cine Demo"))
                .andExpect(jsonPath("$.method").value("PIX"));
        mvc.perform(get(CHECKOUT + "/pix").param("code", "not a pix code"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(9021));
        mvc.perform(get(CHECKOUT + "/pix").param("code", "PIX-PARTNER-SIM|" + chargeId + "|1.00"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(9021));

        mvc.perform(settlement(notice("E1", pixCode, "50.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.invoiceNumber").exists());
        assertEquals(ReservationStatus.CONFIRMED, reservation.getStatus());
        assertEquals("E1", stored.get().getTransactionId());
        assertEquals(PartnerEventType.CHARGE_PAID, lastEvent().getType());

        /*the bank repeats the notice (no answer the first time): same answer, still one CHARGE_PAID*/
        mvc.perform(settlement(notice("E1", pixCode, "50.00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        verify(events, times(1)).publishAfterCommit(any());
        /*another transfer for a charge already paid*/
        mvc.perform(settlement(notice("E2", pixCode, "50.00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9017));
    }

    @Test
    public void bankNoticeWithoutAValidSignatureIsRefused() throws Exception {
        String pixCode = JsonPath.read(charge(PIX), "$.pixQrCode");
        String body = notice("E1", pixCode, "50.00");
        String now = String.valueOf(NOW.getEpochSecond());

        mvc.perform(settlement(body, now, "another-secret"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(9025));
        mvc.perform(settlement(body, String.valueOf(NOW.getEpochSecond() - 301), BANK_SECRET))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(9025));
        mvc.perform(post(PIX_PREFIX + "/settlements").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(9025));
        assertEquals(ReservationStatus.RESERVED, reservation.getStatus());
    }

    @Test
    public void bankNoticeWithAnotherAmountWrongCodeOrInvalidDataIsRefused() throws Exception {
        String chargeId = JsonPath.read(charge(PIX), "$.chargeId");
        String pixCode = "PIX-PARTNER-SIM|" + chargeId + "|50.00";

        mvc.perform(settlement(notice("E1", pixCode, "49.99")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(9024));
        mvc.perform(settlement(notice("E1", "PIX-PARTNER-SIM|other|50.00", "50.00")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(9021));
        mvc.perform(settlement(notice("E 1", pixCode, "50.00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000))
                .andExpect(jsonPath("$.message").value(containsString("endToEndId")));
        mvc.perform(settlement("not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        assertEquals(ReservationStatus.RESERVED, reservation.getStatus());
    }

    @Test
    public void expiredPixIsNotSettled() throws Exception {
        String pixCode = JsonPath.read(charge(PIX), "$.pixQrCode");
        clockAt(NOW.plusSeconds(11 * 60));
        mvc.perform(settlement(notice("E1", pixCode, "50.00"), String.valueOf(NOW.plusSeconds(11 * 60).getEpochSecond()),
                        BANK_SECRET))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9016));
    }

    @Test
    public void cardChargeCannotBeSettledByPixAndTheOldBankRouteIsGone() throws Exception {
        String chargeId = JsonPath.read(charge(CARD), "$.chargeId");
        String fakeCode = "PIX-PARTNER-SIM|" + chargeId + "|50.00";
        mvc.perform(settlement(notice("E1", fakeCode, "50.00")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(9021));
        /*spec 042: the simulated bank left the Cine Demo; the PIX is paid only through the bank notice*/
        mvc.perform(json(post(CHECKOUT + "/charges/" + chargeId + "/pix-payments"),
                        "{\"pixCode\":\"" + fakeCode + "\",\"outcome\":\"APPROVED\"}"))
                .andExpect(status().isNotFound());
        assertEquals(ReservationStatus.RESERVED, reservation.getStatus());
    }
}
