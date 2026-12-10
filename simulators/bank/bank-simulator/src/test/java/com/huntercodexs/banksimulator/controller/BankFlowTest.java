package com.huntercodexs.banksimulator.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.domain.EntryKind;
import com.huntercodexs.banksimulator.domain.EntryStatus;
import com.huntercodexs.banksimulator.domain.ReturnReason;
import com.huntercodexs.banksimulator.pix.NoticeResult;
import com.huntercodexs.banksimulator.pix.ReceiverCharge;
import com.huntercodexs.banksimulator.pix.ReceiverClient;
import com.huntercodexs.banksimulator.service.AccountService;
import com.huntercodexs.banksimulator.service.Ledger;
import com.huntercodexs.banksimulator.service.PixService;
import com.huntercodexs.banksimulator.service.SessionService;
import com.jayway.jsonpath.JsonPath;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HTTP contract of the simulated bank (spec 042): login, balance, statement, demo deposit and the PIX, with the real
 * services, the repositories in memory and only the receiver (the cinema) mocked.
 */
public class BankFlowTest {

    private static final String API = "/bank-simulator/api";
    private static final String CODE = "PIX-PARTNER-SIM|c-1|50.00";
    private static final Instant NOW = Instant.parse("2026-12-09T22:00:00Z");
    private static final LocalDateTime LOCAL_NOW = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);

    private MockMvc mvc;
    private InMemoryBank bank;
    private ReceiverClient receiver;
    private PixService pix;
    private SessionService sessions;
    private AccountEntity maria;

    @Before
    public void setUp() {
        bank = new InMemoryBank();
        receiver = mock(ReceiverClient.class);
        clockAt(NOW);
        maria = bank.accounts.save(AccountEntity.open("0001", "12345-6", "Maria Silva",
                SessionService.PASSWORDS.encode("123456"), new BigDecimal("100.00"), LOCAL_NOW));
        when(receiver.lookup(CODE)).thenReturn(new ReceiverCharge("Cine Demo", new BigDecimal("50.00"), "PENDING",
                LOCAL_NOW.plusMinutes(10), "Filme"));
        when(receiver.notice(any())).thenReturn(NoticeResult.accepted());

        SessionController sessionController = new SessionController();
        sessionController.service = sessions;
        AccountController accountController = new AccountController();
        accountController.sessions = sessions;
        accountController.service = accountService;
        PixController pixController = new PixController();
        pixController.sessions = sessions;
        pixController.service = pix;

        ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mvc = MockMvcBuilders.standaloneSetup(sessionController, accountController, pixController)
                .addPlaceholderValue("api.prefix", API)
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(new StringHttpMessageConverter(), new MappingJackson2HttpMessageConverter(json))
                .build();
    }

    private AccountService accountService;

    private void clockAt(Instant instant) {
        Clock clock = Clock.fixed(instant, ZoneOffset.UTC);
        if (sessions == null) {
            sessions = new SessionService();
            ReflectionTestUtils.setField(sessions, "accounts", bank.accounts);
            ReflectionTestUtils.setField(sessions, "sessions", bank.sessions);
            Ledger ledger = new Ledger();
            ReflectionTestUtils.setField(ledger, "accounts", bank.accounts);
            ReflectionTestUtils.setField(ledger, "entries", bank.entries);
            accountService = new AccountService();
            ReflectionTestUtils.setField(accountService, "accounts", bank.accounts);
            ReflectionTestUtils.setField(accountService, "entries", bank.entries);
            ReflectionTestUtils.setField(accountService, "ledger", ledger);
            pix = new PixService();
            ReflectionTestUtils.setField(pix, "entries", bank.entries);
            ReflectionTestUtils.setField(pix, "sessions", sessions);
            ReflectionTestUtils.setField(pix, "receiver", receiver);
            ReflectionTestUtils.setField(pix, "ledger", ledger);
        }
        ReflectionTestUtils.setField(sessions, "clock", clock);
        ReflectionTestUtils.setField(accountService, "clock", clock);
        ReflectionTestUtils.setField(pix, "clock", clock);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String login() throws Exception {
        String response = mvc.perform(json(post(API + "/sessions"),
                        "{\"branch\":\"0001\",\"account\":\"12345-6\",\"password\":\"123456\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.holderName").value("Maria Silva"))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-09T22:30:00"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(response, "$.token");
    }

    private MockHttpServletRequestBuilder payment(String token, String key, String password) {
        MockHttpServletRequestBuilder request = json(post(API + "/pix/payments"),
                "{\"pixCode\":\"" + CODE + "\",\"password\":\"" + password + "\"}").header("Authorization", token);
        return key == null ? request : request.header("Idempotency-Key", key);
    }

    private BigDecimal balance() {
        return maria.getBalance();
    }

    @Test
    public void loginLogoutAndTheSessionOfEveryRoute() throws Exception {
        String token = login();
        assertEquals(1, bank.sessionRows.size());
        assertEquals(64, bank.sessionRows.get(0).getTokenHash().length());

        mvc.perform(get(API + "/accounts/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holderName").value("Maria Silva"))
                .andExpect(jsonPath("$.branch").value("0001"))
                .andExpect(jsonPath("$.account").value("12345-6"))
                .andExpect(jsonPath("$.balance").value(100.00));
        for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[]{
                get(API + "/accounts/me"), get(API + "/accounts/me").header("Authorization", "Bearer unknown"),
                get(API + "/accounts/me/statement").header("Authorization", "Basic x"),
                json(post(API + "/pix/preview"), "{\"pixCode\":\"" + CODE + "\"}")}) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value(14003));
        }
        /*the session ends after 30 minutes*/
        clockAt(NOW.plusSeconds(30 * 60));
        mvc.perform(get(API + "/accounts/me").header("Authorization", token))
                .andExpect(jsonPath("$.errorCode").value(14003));
        clockAt(NOW);
        mvc.perform(delete(API + "/sessions").header("Authorization", token)).andExpect(status().isNoContent());
        mvc.perform(get(API + "/accounts/me").header("Authorization", token))
                .andExpect(jsonPath("$.errorCode").value(14003));
    }

    @Test
    public void wrongPasswordsLockTheAccount() throws Exception {
        String wrong = "{\"branch\":\"0001\",\"account\":\"12345-6\",\"password\":\"000000\"}";
        mvc.perform(json(post(API + "/sessions"), "{\"branch\":\"0001\",\"account\":\"99999-9\",\"password\":\"1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(14001));
        mvc.perform(json(post(API + "/sessions"), wrong)).andExpect(jsonPath("$.errorCode").value(14001));
        mvc.perform(json(post(API + "/sessions"), wrong)).andExpect(jsonPath("$.errorCode").value(14001));
        mvc.perform(json(post(API + "/sessions"), wrong))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.errorCode").value(14002));
        /*locked even with the right password, until the 15 minutes pass*/
        mvc.perform(json(post(API + "/sessions"), "{\"branch\":\"0001\",\"account\":\"12345-6\",\"password\":\"123456\"}"))
                .andExpect(jsonPath("$.errorCode").value(14002));
        clockAt(NOW.plusSeconds(15 * 60));
        mvc.perform(json(post(API + "/sessions"), "{\"branch\":\"0001\",\"account\":\"12345-6\",\"password\":\"123456\"}"))
                .andExpect(status().isCreated());
        mvc.perform(json(post(API + "/sessions"), "{\"branch\":\"0001\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(14000))
                .andExpect(jsonPath("$.message").value("Invalid data, please check the request [account, password]"));
    }

    @Test
    public void depositAndStatementMostRecentFirst() throws Exception {
        String token = login();
        mvc.perform(json(post(API + "/accounts/me/deposits"), "{\"amount\":250.5}").header("Authorization", token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("DEPOSIT"))
                .andExpect(jsonPath("$.status").value("SETTLED"))
                .andExpect(jsonPath("$.amount").value(250.50));
        assertEquals(new BigDecimal("350.50"), balance());
        for (String invalid : new String[]{"0", "-5", "1.001", "1000.01"}) {
            mvc.perform(json(post(API + "/accounts/me/deposits"), "{\"amount\":" + invalid + "}")
                            .header("Authorization", token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value(14004));
        }
        clockAt(NOW.plusSeconds(60));
        mvc.perform(payment(token, "k1", "123456")).andExpect(status().isCreated());

        mvc.perform(get(API + "/accounts/me/statement").param("size", "1").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "2"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].kind").value("PIX_OUT"))
                .andExpect(jsonPath("$[0].counterparty").value("Cine Demo"));
        mvc.perform(get(API + "/accounts/me/statement").param("size", "51").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(14000));
    }

    @Test
    public void previewShowsReceiverAndAmountOrTheReason() throws Exception {
        String token = login();
        mvc.perform(json(post(API + "/pix/preview"), "{\"pixCode\":\" " + CODE + " \"}").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiverName").value("Cine Demo"))
                .andExpect(jsonPath("$.amount").value(50.00))
                .andExpect(jsonPath("$.expiresAt").value("2026-12-09T22:10:00"))
                .andExpect(jsonPath("$.description").value("Filme"));

        when(receiver.lookup("UNKNOWN")).thenThrow(new ApiException(ApiError.UNKNOWN_PIX_CODE));
        when(receiver.lookup("PAID")).thenReturn(new ReceiverCharge("Cine Demo", BigDecimal.TEN, "PAID", null, null));
        when(receiver.lookup("LATE")).thenReturn(new ReceiverCharge("Cine Demo", BigDecimal.TEN, "PENDING",
                LOCAL_NOW, null));
        when(receiver.lookup("DOWN")).thenThrow(new ApiException(ApiError.RECEIVER_UNAVAILABLE));
        String[][] cases = {{"UNKNOWN", "422", "14010"}, {"PAID", "409", "14011"}, {"LATE", "409", "14011"},
                {"DOWN", "502", "14012"}};
        for (String[] item : cases) {
            mvc.perform(json(post(API + "/pix/preview"), "{\"pixCode\":\"" + item[0] + "\"}")
                            .header("Authorization", token))
                    .andExpect(status().is(Integer.parseInt(item[1])))
                    .andExpect(jsonPath("$.errorCode").value(Integer.parseInt(item[2])));
        }
    }

    @Test
    public void paymentDebitsTellsTheReceiverAndIsPaidOncePerKey() throws Exception {
        String token = login();
        String receipt = mvc.perform(payment(token, "k1", "123456"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SETTLED"))
                .andExpect(jsonPath("$.receiverName").value("Cine Demo"))
                .andExpect(jsonPath("$.amount").value(50.00))
                .andExpect(jsonPath("$.description").value("Filme"))
                .andReturn().getResponse().getContentAsString();
        String endToEndId = JsonPath.read(receipt, "$.endToEndId");
        assertEquals(32, endToEndId.length());
        assertEquals(new BigDecimal("50.00"), balance());
        verify(receiver, times(1)).notice(any());

        /*the app repeats the confirmation (no answer the first time): same receipt, no second debit*/
        mvc.perform(payment(token, "k1", "123456"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endToEndId").value(endToEndId));
        assertEquals(new BigDecimal("50.00"), balance());
        verify(receiver, times(1)).notice(any());

        mvc.perform(payment(token, null, "123456"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(14015));
        mvc.perform(payment(token, new String(new char[65]).replace('\0', 'k'), "123456"))
                .andExpect(jsonPath("$.errorCode").value(14015));
    }

    @Test
    public void wrongPasswordOrShortBalanceDoesNotPay() throws Exception {
        String token = login();
        mvc.perform(payment(token, "k1", "000000"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(14014));
        mvc.perform(payment(token, "k1", "000000")).andExpect(jsonPath("$.errorCode").value(14014));
        mvc.perform(payment(token, "k1", "000000"))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.errorCode").value(14002));
        assertEquals(new BigDecimal("100.00"), balance());

        clockAt(NOW.plusSeconds(15 * 60));
        when(receiver.lookup(CODE)).thenReturn(new ReceiverCharge("Cine Demo", new BigDecimal("100.01"), "PENDING",
                LOCAL_NOW.plusMinutes(30), "Filme"));
        mvc.perform(payment(token, "k2", "123456"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value(14013));
        assertEquals(new BigDecimal("100.00"), balance());
        verify(receiver, never()).notice(any());
        assertEquals(0, bank.entryRows.size());
    }

    @Test
    public void receiverRefusalReturnsTheMoney() throws Exception {
        String token = login();
        when(receiver.notice(any())).thenReturn(NoticeResult.refused(ReturnReason.CHARGE_EXPIRED));
        mvc.perform(payment(token, "k1", "123456"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("RETURNED"))
                .andExpect(jsonPath("$.returnReason").value("CHARGE_EXPIRED"));
        assertEquals(new BigDecimal("100.00"), balance());
        assertEquals(2, bank.entryRows.size());
        EntryEntity back = bank.entryRows.get(1);
        assertEquals(EntryKind.PIX_RETURN, back.getKind());
        assertEquals(ReturnReason.CHARGE_EXPIRED, back.getReturnReason());
    }

    @Test
    public void receiverWithoutAnswerIsToldAgainAndTheMoneyReturnsAfterTheLastTry() throws Exception {
        String token = login();
        when(receiver.notice(any())).thenReturn(NoticeResult.unavailable());
        mvc.perform(payment(token, "k1", "123456"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_NOTICE"));
        assertEquals(new BigDecimal("50.00"), balance());

        /*not due yet: nothing is sent*/
        assertEquals(0, pix.retryNotices());
        clockAt(NOW.plusSeconds(30));
        when(receiver.notice(any())).thenReturn(NoticeResult.accepted());
        assertEquals(1, pix.retryNotices());
        assertEquals(EntryStatus.SETTLED, bank.entryRows.get(0).getStatus());
        assertEquals(0, pix.retryNotices());

        /*another PIX whose receiver never answers: returned at the 10th notice*/
        when(receiver.notice(any())).thenReturn(NoticeResult.unavailable());
        mvc.perform(payment(token, "k2", "123456")).andExpect(jsonPath("$.status").value("PENDING_NOTICE"));
        assertEquals(new BigDecimal("0.00"), balance());
        for (int attempt = 2; attempt <= 10; attempt++) {
            clockAt(NOW.plusSeconds(30L * attempt));
            assertEquals(1, pix.retryNotices());
        }
        EntryEntity second = bank.entryRows.get(1);
        assertEquals(EntryStatus.RETURNED, second.getStatus());
        assertEquals(ReturnReason.RECEIVER_UNAVAILABLE, second.getReturnReason());
        assertEquals(new BigDecimal("50.00"), balance());
        /*2 notices of the first PIX (no answer, then accepted) + 10 of the second; the settled one is never sent again*/
        verify(receiver, times(12)).notice(any());
    }
}
