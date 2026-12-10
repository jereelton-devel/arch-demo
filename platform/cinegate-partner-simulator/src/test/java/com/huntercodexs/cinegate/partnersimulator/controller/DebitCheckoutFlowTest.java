package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.card.CardIssuerClient;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnersimulator.config.security.ApiKeyInterceptor;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvent;
import com.huntercodexs.cinegate.partnersimulator.domain.PartnerEventType;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import com.huntercodexs.cinegate.partnersimulator.event.WebhookSigner;
import com.huntercodexs.cinegate.partnersimulator.service.ChargeService;
import com.huntercodexs.cinegate.partnersimulator.service.CheckoutService;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import com.jayway.jsonpath.JsonPath;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Debit card in the partner checkout (spec 043): the cinema asks the bank of the card (found by the BIN), signed as a
 * merchant, with the bank answered by a MockRestServiceServer; real CheckoutService and ChargeService.
 */
public class DebitCheckoutFlowTest {

    private static final String API = "/partner-simulator/api";
    private static final String CHECKOUT = "/partner-simulator/checkout";
    private static final String KEY = "test-api-key";
    private static final String BANK = "http://bank.test/bank-simulator";
    private static final String SECRET = "merchant-secret";
    private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");
    private static final String DEBIT = "{\"amount\":50.00,\"method\":\"DEBIT_CARD\"}";
    private static final String BANK_CARD = "5067991234567898";

    private MockMvc mvc;
    private MockRestServiceServer bank;
    private ReservationEntity reservation;
    private PartnerEvents events;
    private final AtomicReference<ChargeEntity> stored = new AtomicReference<>();

    @Before
    public void setUp() {
        LocalDateTime now = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);
        ShowtimeEntity showtime = ShowtimeEntity.create("Filme", "Sala 1", now.plusDays(1), Money.of("25"),
                RoomLayout.of(2, 2));
        ReflectionTestUtils.setField(showtime, "id", 1L);
        reservation = ReservationEntity.reserve(showtime, SeatSelection.of(Arrays.asList("A1", "A2")), now,
                now.plusMinutes(10), null);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        RestTemplate restTemplate = new RestTemplate();
        bank = MockRestServiceServer.bindTo(restTemplate).build();
        CardIssuerClient issuers = new CardIssuerClient("506799=" + BANK, "CINE-DEMO:" + SECRET, restTemplate, clock);

        ChargeService charges = new ChargeService();
        ReservationRepository reservations = mock(ReservationRepository.class);
        ChargeRepository chargeRepository = mock(ChargeRepository.class);
        events = mock(PartnerEvents.class);
        ReflectionTestUtils.setField(charges, "reservationRepository", reservations);
        ReflectionTestUtils.setField(charges, "chargeRepository", chargeRepository);
        ReflectionTestUtils.setField(charges, "events", events);
        ReflectionTestUtils.setField(charges, "clock", clock);
        ReflectionTestUtils.setField(charges, "cardIssuers", issuers);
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

        CheckoutService checkout = new CheckoutService();
        ReflectionTestUtils.setField(checkout, "chargeRepository", chargeRepository);
        ReflectionTestUtils.setField(checkout, "charges", charges);
        ReflectionTestUtils.setField(checkout, "clock", clock);
        ReflectionTestUtils.setField(checkout, "cardIssuers", issuers);

        ReservationController reservationController = new ReservationController();
        reservationController.service = mock(ReservationService.class);
        reservationController.charges = charges;
        CheckoutController checkoutController = new CheckoutController();
        checkoutController.service = checkout;
        mvc = MockMvcBuilders.standaloneSetup(reservationController, checkoutController)
                .addPlaceholderValue("api.prefix", API)
                .addPlaceholderValue("checkout.prefix", CHECKOUT)
                .addMappedInterceptors(new String[]{API + "/**"}, new ApiKeyInterceptor(KEY))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String chargeId() throws Exception {
        String body = mvc.perform(json(post(API + "/reservations/" + reservation.getCode().value() + "/charge"), DEBIT)
                        .header("X-Api-Key", KEY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.method").value("DEBIT_CARD"))
                .andReturn().getResponse().getContentAsString();
        String chargeId = JsonPath.read(body, "$.chargeId");
        assertEquals("http://localhost:4300/checkout/" + chargeId, JsonPath.read(body, "$.checkoutUrl"));
        return chargeId;
    }

    private static String card(String number, String cvv) {
        return "{\"holder\":\"MARIA SILVA\",\"number\":\"" + number + "\",\"expiry\":\"12/31\",\"cvv\":\"" + cvv + "\"}";
    }

    private MockHttpServletRequestBuilder debit(String chargeId, String body) {
        return json(post(CHECKOUT + "/charges/" + chargeId + "/debit-payments"), body);
    }

    @Test
    public void approvedDebitPaysTheChargeWithTheAuthorizationCode() throws Exception {
        String chargeId = chargeId();
        bank.expect(once(), requestTo(BANK + "/card/authorizations"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Merchant-Id", "CINE-DEMO"))
                .andExpect(header("X-Timestamp", String.valueOf(NOW.getEpochSecond())))
                .andExpect(request -> {
                    byte[] body = ((org.springframework.mock.http.client.MockClientHttpRequest) request).getBodyAsBytes();
                    assertEquals(WebhookSigner.sign(SECRET, String.valueOf(NOW.getEpochSecond()), body),
                            request.getHeaders().getFirst("X-Signature"));
                })
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath("$.merchantReference").value(chargeId))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath("$.number").value(BANK_CARD))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath("$.amount").value(50.00))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath("$.description").value("Filme"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"authorizationCode\":\"AB23CD45EF\",\"status\":\"APPROVED\",\"amount\":50.00}"));

        mvc.perform(debit(chargeId, card("5067 9912 3456 7898", "123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.method").value("DEBIT_CARD"))
                .andExpect(jsonPath("$.invoiceNumber").exists());
        bank.verify();
        assertEquals("AB23CD45EF", stored.get().getTransactionId());
        assertEquals("506799", stored.get().getCardIssuer());
        ArgumentCaptor<PartnerEvent> captor = ArgumentCaptor.forClass(PartnerEvent.class);
        verify(events, atLeastOnce()).publishAfterCommit(captor.capture());
        assertEquals(PartnerEventType.CHARGE_PAID, captor.getValue().getType());

        /*the platform asks the refund (order canceled): the bank gives the money back first*/
        bank.reset();
        bank.expect(once(), requestTo(BANK + "/card/authorizations/AB23CD45EF/refunds"))
                .andExpect(header("X-Merchant-Id", "CINE-DEMO"))
                .andRespond(withSuccess("{\"status\":\"REFUNDED\"}", MediaType.APPLICATION_JSON));
        mvc.perform(post(API + "/reservations/" + reservation.getCode().value() + "/charge/refund")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));
        bank.verify();
    }

    @Test
    public void declinedDebitKeepsTheChargePendingWithTheReason() throws Exception {
        String chargeId = chargeId();
        bank.expect(once(), requestTo(BANK + "/card/authorizations"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorCode\":14013,\"message\":\"Insufficient balance\"}"));
        mvc.perform(debit(chargeId, card(BANK_CARD, "123")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(9027))
                .andExpect(jsonPath("$.reason").value("INSUFFICIENT_BALANCE"));
        assertEquals("PENDING", stored.get().getStatus().name());

        /*another card, but of a bank the cinema does not know: declined without calling any bank*/
        mvc.perform(debit(chargeId, card("4111111111111111", "123")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.reason").value("CARD_NOT_ACCEPTED"));
        /*invalid fields: checked by the cinema*/
        mvc.perform(debit(chargeId, card("5067991234567890", "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9019))
                .andExpect(jsonPath("$.message", not(containsString("5067"))));
        bank.verify();
        verify(events, never()).publishAfterCommit(any());

        /*the bank is down: 502, still pending*/
        bank.reset();
        bank.expect(once(), requestTo(BANK + "/card/authorizations")).andRespond(withServerError());
        mvc.perform(debit(chargeId, card(BANK_CARD, "123")))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errorCode").value(9026));
        assertEquals("PENDING", stored.get().getStatus().name());
        mvc.perform(get(CHECKOUT + "/charges/" + chargeId))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.method").value("DEBIT_CARD"));
    }

    @Test
    public void debitAndCreditDoNotMix() throws Exception {
        String chargeId = chargeId();
        mvc.perform(json(post(CHECKOUT + "/charges/" + chargeId + "/card-payments"), card(BANK_CARD, "123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9020));
        bank.verify();
    }

    @Test
    public void reasonsOfTheBank() {
        String[][] cases = {{"14021", "INVALID_CARD"}, {"14022", "CARD_BLOCKED"}, {"14023", "CARD_EXPIRED"},
                {"14024", "WRONG_CVV"}, {"14002", "ACCOUNT_LOCKED"}, {"14099", "DECLINED"}};
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        CardIssuerClient client = new CardIssuerClient("506799=" + BANK, "CINE-DEMO:" + SECRET, restTemplate,
                Clock.fixed(NOW, ZoneOffset.UTC));
        for (String[] item : cases) {
            server.expect(requestTo(BANK + "/card/authorizations"))
                    .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY).contentType(MediaType.APPLICATION_JSON)
                            .body("{\"errorCode\":" + item[0] + "}"));
        }
        for (String[] item : cases) {
            assertEquals(item[1], client.authorize("506799", "CINE-DEMO", "r", "M", BANK_CARD, "12/31", "123",
                    java.math.BigDecimal.TEN, "d").getDeclineReason());
        }
        assertFalse(client.issuerOf("411111").isPresent());
        assertTrue(client.issuerOf(BANK_CARD).isPresent());
    }
}
