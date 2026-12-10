package com.huntercodexs.banksimulator.pix;

import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.domain.ReturnReason;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.Assert.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** The bank talking to the receiver of a PIX (spec 042): look-up before paying and the signed notice after it. */
public class ReceiverClientTest {

    private static final String BASE = "http://cinema/partner-simulator";
    private static final String CODE = "PIX-PARTNER-SIM|c-1|50.00";
    private static final Instant NOW = Instant.parse("2026-12-09T22:00:00Z");

    private ReceiverClient client;
    private MockRestServiceServer server;

    @Before
    public void setUp() {
        client = new ReceiverClient("PIX-PARTNER-SIM=" + BASE + "/, OTHER=http://other", "secret", "Banco Demo",
                1000, 1000, Clock.fixed(NOW, ZoneOffset.UTC));
        server = MockRestServiceServer.bindTo(client.rest).build();
    }

    private static EntryEntity pix() {
        AccountEntity account = AccountEntity.open("0001", "12345-6", "Maria", "h", new BigDecimal("100"),
                LocalDateTime.of(2026, 12, 9, 22, 0));
        return EntryEntity.pixOut(account, "k", CODE, "Cine Demo", "Filme", new BigDecimal("50.00"), "E1",
                LocalDateTime.of(2026, 12, 9, 22, 0));
    }

    @Test
    public void receiversByThePrefixOfTheCode() {
        assertEquals(BASE, ReceiverClient.parse("PIX-PARTNER-SIM=" + BASE + "/").get("PIX-PARTNER-SIM"));
        assertTrue(ReceiverClient.parse("").isEmpty());
        for (String unknown : new String[]{"UNKNOWN|c|1.00", "no bar", ""}) {
            try {
                client.lookup(unknown);
                fail(unknown);
            } catch (ApiException e) {
                assertEquals(14010, e.getErrorCode());
            }
        }
    }

    @Test
    public void lookupReadsReceiverAmountStatusAndDeadline() {
        server.expect(requestTo(BASE + "/checkout/pix?code=PIX-PARTNER-SIM%7Cc-1%7C50.00"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"chargeId\":\"c-1\",\"partnerName\":\"Cine Demo\",\"method\":\"PIX\","
                        + "\"status\":\"PENDING\",\"amount\":50.0,\"expiresAt\":\"2026-12-09T22:10:00\","
                        + "\"movieTitle\":\"Filme\"}", MediaType.APPLICATION_JSON));

        ReceiverCharge charge = client.lookup(CODE);
        assertEquals("Cine Demo", charge.getReceiverName());
        assertEquals(new BigDecimal("50.00"), charge.getAmount());
        assertEquals(LocalDateTime.of(2026, 12, 9, 22, 10), charge.getExpiresAt());
        assertEquals("Filme", charge.getDescription());
        assertTrue(charge.isPayable(LocalDateTime.of(2026, 12, 9, 22, 9)));
        assertFalse(charge.isPayable(LocalDateTime.of(2026, 12, 9, 22, 10)));
        server.verify();
    }

    @Test
    public void lookupUnknownOrUnavailable() {
        server.expect(requestTo(BASE + "/checkout/pix?code=PIX-PARTNER-SIM%7Cc-1%7C50.00"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY));
        server.expect(requestTo(BASE + "/checkout/pix?code=PIX-PARTNER-SIM%7Cc-1%7C50.00"))
                .andRespond(withServerError());
        int[] codes = new int[2];
        for (int i = 0; i < 2; i++) {
            try {
                client.lookup(CODE);
            } catch (ApiException e) {
                codes[i] = e.getErrorCode();
            }
        }
        assertArrayEquals(new int[]{14010, 14012}, codes);
    }

    @Test
    public void noticeIsSignedOverTheRawBodyAndAccepted() {
        String timestamp = String.valueOf(NOW.getEpochSecond());
        server.expect(requestTo(BASE + "/pix/settlements"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Timestamp", timestamp))
                .andExpect(jsonPath("$.endToEndId").value("E1"))
                .andExpect(jsonPath("$.pixCode").value(CODE))
                .andExpect(jsonPath("$.amount").value(50.00))
                .andExpect(jsonPath("$.payerBank").value("Banco Demo"))
                .andExpect(request -> {
                    byte[] body = ((org.springframework.mock.http.client.MockClientHttpRequest) request).getBodyAsBytes();
                    assertEquals(NoticeSigner.sign("secret", timestamp, body),
                            request.getHeaders().getFirst("X-Signature"));
                    assertFalse(new String(body, StandardCharsets.UTF_8).contains("Maria"));
                })
                .andRespond(withSuccess("{\"status\":\"PAID\"}", MediaType.APPLICATION_JSON));

        assertEquals(NoticeResult.Outcome.ACCEPTED, client.notice(pix()).getOutcome());
        server.verify();
    }

    @Test
    public void noticeRefusedByTheReceiverOrWithoutAnswer() {
        String[][] refusals = {{"9016", "CHARGE_EXPIRED"}, {"9017", "CHARGE_NOT_PENDING"}, {"9024", "AMOUNT_MISMATCH"},
                {"9021", "UNKNOWN_CODE"}, {"9025", "REJECTED"}};
        for (String[] refusal : refusals) {
            server.expect(requestTo(BASE + "/pix/settlements"))
                    .andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON)
                            .body("{\"errorCode\":" + refusal[0] + ",\"message\":\"no\"}"));
        }
        server.expect(requestTo(BASE + "/pix/settlements")).andRespond(withServerError());
        for (String[] refusal : refusals) {
            NoticeResult result = client.notice(pix());
            assertEquals(NoticeResult.Outcome.REFUSED, result.getOutcome());
            assertEquals(ReturnReason.valueOf(refusal[1]), result.getReason());
        }
        assertEquals(NoticeResult.Outcome.UNAVAILABLE, client.notice(pix()).getOutcome());
        server.verify();
    }
}
