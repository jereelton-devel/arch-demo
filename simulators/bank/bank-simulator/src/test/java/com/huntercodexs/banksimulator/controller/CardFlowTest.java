package com.huntercodexs.banksimulator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huntercodexs.banksimulator.card.MerchantDirectory;
import com.huntercodexs.banksimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.domain.CardNumbers;
import com.huntercodexs.banksimulator.domain.EntryKind;
import com.huntercodexs.banksimulator.pix.NoticeSigner;
import com.huntercodexs.banksimulator.service.CardAuthorizationService;
import com.huntercodexs.banksimulator.service.CardService;
import com.huntercodexs.banksimulator.service.Ledger;
import com.huntercodexs.banksimulator.service.SessionService;
import com.jayway.jsonpath.JsonPath;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.validation.Validation;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.Assert.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Debit card of the simulated bank (spec 043): the virtual card of the customer (session routes) and the
 * authorizations and refunds asked by the merchants (signed routes), with the repositories in memory.
 */
public class CardFlowTest {

    private static final String API = "/bank-simulator/api";
    private static final String CARD = "/bank-simulator/card";
    private static final Instant NOW = Instant.parse("2026-12-09T22:00:00Z");
    private static final String SECRET = "cine-demo-secret";

    private MockMvc mvc;
    private InMemoryBank bank;
    private AccountEntity maria;
    private SessionService sessions;
    private CardService cardService;
    private CardAuthorizationService authorizationService;
    private MerchantDirectory merchants;
    private String token;
    private String number;
    private String expiry;
    private String cvv;

    @Before
    public void setUp() throws Exception {
        bank = new InMemoryBank();
        maria = bank.accounts.save(AccountEntity.open("0001", "12345-6", "Maria Silva",
                SessionService.PASSWORDS.encode("123456"), new BigDecimal("100.00"),
                LocalDateTime.ofInstant(NOW, ZoneOffset.UTC)));
        sessions = new SessionService();
        ReflectionTestUtils.setField(sessions, "accounts", bank.accounts);
        ReflectionTestUtils.setField(sessions, "sessions", bank.sessions);
        Ledger ledger = new Ledger();
        ReflectionTestUtils.setField(ledger, "accounts", bank.accounts);
        ReflectionTestUtils.setField(ledger, "entries", bank.entries);
        ReflectionTestUtils.setField(ledger, "cards", bank.cards);
        ReflectionTestUtils.setField(ledger, "authorizations", bank.authorizations);
        cardService = new CardService();
        ReflectionTestUtils.setField(cardService, "cards", bank.cards);
        ReflectionTestUtils.setField(cardService, "sessions", sessions);
        authorizationService = new CardAuthorizationService();
        ReflectionTestUtils.setField(authorizationService, "cards", bank.cards);
        ReflectionTestUtils.setField(authorizationService, "authorizations", bank.authorizations);
        ReflectionTestUtils.setField(authorizationService, "cardService", cardService);
        ReflectionTestUtils.setField(authorizationService, "ledger", ledger);
        ReflectionTestUtils.setField(authorizationService, "accounts", bank.accounts);
        clockAt(NOW);

        SessionController sessionController = new SessionController();
        sessionController.service = sessions;
        CardController cardController = new CardController();
        cardController.sessions = sessions;
        cardController.service = cardService;
        MerchantCardController merchantController = new MerchantCardController();
        merchantController.service = authorizationService;
        merchantController.validator = Validation.buildDefaultValidatorFactory().getValidator();
        ReflectionTestUtils.setField(merchantController, "merchants", new MerchantDirectory(
                "CINE-DEMO:Cine Demo:" + SECRET + ", CINE-CENTRO:Cine Demo Centro:other", 300, Clock.fixed(NOW, ZoneOffset.UTC)));
        AccountController accountController = new AccountController();
        accountController.sessions = sessions;
        com.huntercodexs.banksimulator.service.AccountService accountService =
                new com.huntercodexs.banksimulator.service.AccountService();
        ReflectionTestUtils.setField(accountService, "accounts", bank.accounts);
        ReflectionTestUtils.setField(accountService, "entries", bank.entries);
        accountController.service = accountService;

        ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mvc = MockMvcBuilders.standaloneSetup(sessionController, cardController, merchantController, accountController)
                .addPlaceholderValue("api.prefix", API)
                .addPlaceholderValue("bank.card.prefix", CARD)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new ByteArrayHttpMessageConverter(), new StringHttpMessageConverter(),
                        new MappingJackson2HttpMessageConverter(json))
                .build();
        token = "Bearer " + JsonPath.read(mvc.perform(json(post(API + "/sessions"),
                "{\"branch\":\"0001\",\"account\":\"12345-6\",\"password\":\"123456\"}"))
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    private void clockAt(Instant instant) {
        Clock clock = Clock.fixed(instant, ZoneOffset.UTC);
        ReflectionTestUtils.setField(sessions, "clock", clock);
        ReflectionTestUtils.setField(cardService, "clock", clock);
        ReflectionTestUtils.setField(authorizationService, "clock", clock);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions issue() throws Exception {
        ResultActions result = mvc.perform(json(post(API + "/cards/me"), "{\"password\":\"123456\"}")
                .header("Authorization", token));
        String body = result.andReturn().getResponse().getContentAsString();
        number = JsonPath.read(body, "$.number");
        expiry = JsonPath.read(body, "$.expiry");
        cvv = JsonPath.read(body, "$.cvv");
        return result;
    }

    private String purchase(String reference, String cardNumber, String cardExpiry, String cardCvv, String amount) {
        return "{\"merchantReference\":\"" + reference + "\",\"number\":\"" + cardNumber + "\",\"expiry\":\"" + cardExpiry
                + "\",\"cvv\":\"" + cardCvv + "\",\"holder\":\"MARIA SILVA\",\"amount\":" + amount
                + ",\"description\":\"Ingressos - Filme\"}";
    }

    private ResultActions signed(String path, String body, String merchant, String secret, long timestamp)
            throws Exception {
        byte[] raw = body.getBytes(StandardCharsets.UTF_8);
        String ts = String.valueOf(timestamp);
        return mvc.perform(post(CARD + path).contentType(MediaType.APPLICATION_JSON).content(raw)
                .header("X-Merchant-Id", merchant).header("X-Timestamp", ts)
                .header("X-Signature", NoticeSigner.sign(secret, ts, raw)));
    }

    private ResultActions authorize(String body) throws Exception {
        return signed("/authorizations", body, "CINE-DEMO", SECRET, NOW.getEpochSecond());
    }

    @Test
    public void virtualCardIsShownOnceAndStoredOnlyAsHashes() throws Exception {
        mvc.perform(get(API + "/cards/me").header("Authorization", token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(14026));
        mvc.perform(json(post(API + "/cards/me"), "{\"password\":\"000000\"}").header("Authorization", token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(14014));

        issue().andExpect(status().isCreated())
                .andExpect(jsonPath("$.holderName").value("Maria Silva"))
                .andExpect(jsonPath("$.expiry").value("12/31"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        assertTrue(number, number.matches("506799\\d{10}") && CardNumbers.luhn(number));
        assertTrue(cvv.matches("\\d{3}"));
        assertEquals(1, bank.cardRows.size());
        String stored = bank.cardRows.get(0).getNumberHash() + bank.cardRows.get(0).getCvvHash();
        assertFalse(stored.contains(number));
        assertEquals(number.substring(12), bank.cardRows.get(0).getLast4());

        mvc.perform(get(API + "/cards/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.last4").value(number.substring(12)))
                .andExpect(jsonPath("$.number").doesNotExist())
                .andExpect(jsonPath("$.cvv").doesNotExist());

        /*a new card cancels the old one*/
        String old = number;
        issue().andExpect(status().isCreated());
        assertNotEquals(old, number);
        assertEquals("CANCELED", bank.cardRows.get(0).getStatus().name());
        authorize(purchase("c-old", old, expiry, "000", "10.00"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(14021));
    }

    @Test
    public void purchaseDebitsOnceAndIsRefundedOnce() throws Exception {
        issue();
        String body = authorize(purchase("charge-1", number.substring(0, 4) + " " + number.substring(4), expiry, cvv,
                "25.0"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.amount").value(25.00))
                .andExpect(jsonPath("$.merchantReference").value("charge-1"))
                .andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(body, "$.authorizationCode");
        assertTrue(code.matches("[A-Z0-9]{10}"));
        assertEquals(new BigDecimal("75.00"), maria.getBalance());

        /*the merchant asks again (no answer the first time): same authorization, no second debit*/
        authorize(purchase("charge-1", number, expiry, cvv, "25.00"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorizationCode").value(code));
        assertEquals(new BigDecimal("75.00"), maria.getBalance());

        mvc.perform(get(API + "/accounts/me/statement").header("Authorization", token))
                .andExpect(jsonPath("$[0].kind").value("CARD_DEBIT"))
                .andExpect(jsonPath("$[0].counterparty").value("Cine Demo"))
                .andExpect(jsonPath("$[0].description").value("Ingressos - Filme"));

        signed("/authorizations/" + code + "/refunds", "", "CINE-DEMO", SECRET, NOW.getEpochSecond())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refundedAt").value("2026-12-09T22:00:00"));
        signed("/authorizations/" + code + "/refunds", "", "CINE-DEMO", SECRET, NOW.getEpochSecond())
                .andExpect(status().isOk());
        assertEquals(new BigDecimal("100.00"), maria.getBalance());
        assertEquals(EntryKind.CARD_REFUND, bank.entryRows.get(1).getKind());
        assertEquals(2, bank.entryRows.size());

        /*another merchant does not see this authorization*/
        signed("/authorizations/" + code + "/refunds", "", "CINE-CENTRO", "other", NOW.getEpochSecond())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(14025));
    }

    @Test
    public void declinesNeverDebit() throws Exception {
        issue();
        String[][] cases = {
                {purchase("r1", "5067990000000000", expiry, cvv, "10"), "14021"},
                {purchase("r2", number, "01/30", cvv, "10"), "14021"},
                {purchase("r3", number, expiry, cvv.equals("000") ? "001" : "000", "10"), "14024"},
                {purchase("r4", number, expiry, cvv, "100.01"), "14013"}};
        for (String[] item : cases) {
            authorize(item[0])
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.errorCode").value(Integer.parseInt(item[1])));
        }
        mvc.perform(json(post(API + "/cards/me/block"), "{\"password\":\"123456\"}").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
        authorize(purchase("r5", number, expiry, cvv, "10")).andExpect(jsonPath("$.errorCode").value(14022));
        mvc.perform(json(post(API + "/cards/me/unblock"), "{\"password\":\"123456\"}").header("Authorization", token))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        /*the card expires at the end of its month*/
        clockAt(Instant.parse("2032-01-01T00:00:00Z"));
        authorize(purchase("r6", number, expiry, cvv, "10")).andExpect(status().isUnprocessableEntity());
        assertEquals(new BigDecimal("100.00"), maria.getBalance());
        assertTrue(bank.entryRows.isEmpty());
        assertTrue(bank.authorizationRows.isEmpty());
    }

    @Test
    public void onlyAccreditedMerchantsWithAValidSignature() throws Exception {
        issue();
        String body = purchase("s1", number, expiry, cvv, "10");
        signed("/authorizations", body, "CINE-DEMO", "wrong", NOW.getEpochSecond())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(14027));
        signed("/authorizations", body, "UNKNOWN", SECRET, NOW.getEpochSecond())
                .andExpect(jsonPath("$.errorCode").value(14027));
        signed("/authorizations", body, "CINE-DEMO", SECRET, NOW.getEpochSecond() - 301)
                .andExpect(jsonPath("$.errorCode").value(14027));
        mvc.perform(post(CARD + "/authorizations").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.errorCode").value(14027));
        authorize("{\"merchantReference\":\"x\",\"number\":\"abc\",\"amount\":0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(14000))
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [cvv, expiry, number]"));
        authorize("not json").andExpect(jsonPath("$.errorCode").value(14000));
        authorize(purchase("s2", number, expiry, cvv, "0")).andExpect(jsonPath("$.errorCode").value(14000));
        assertEquals(new BigDecimal("100.00"), maria.getBalance());
    }
}
