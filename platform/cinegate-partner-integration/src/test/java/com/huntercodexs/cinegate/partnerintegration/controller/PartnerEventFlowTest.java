package com.huntercodexs.cinegate.partnerintegration.controller;

import static org.junit.Assert.assertEquals;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiError;
import com.huntercodexs.cinegate.partnerintegration.dto.ChargeDto;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnerintegration.config.partner.PartnerCredentials;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerEventRepository;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationDto;
import com.huntercodexs.cinegate.partnerintegration.event.PartnerEventForwarder;
import com.huntercodexs.cinegate.partnerintegration.service.PartnerEventService;
import com.huntercodexs.cinegate.partnerintegration.service.PartnerService;
import com.huntercodexs.cinegate.partnerintegration.webhook.WebhookSignatureVerifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the partner webhook (spec 003) as the ROUTER delivers it: X-Partner-Code injected, raw body
 * signed with HMAC. Repositories and the forwarder are mocked; no database, no network.
 */
public class PartnerEventFlowTest {

    private static final String API = "/huntercodexs/api/v1/cinegate";
    private static final String EVENTS = API + "/partners/events";
    private static final String SECRET = "flow-webhook-secret";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    private static final String TS = String.valueOf(NOW.getEpochSecond());
    private static final String BODY = "{\"eventId\":\"ev-9\",\"type\":\"SHOWTIME_CANCELED\","
            + "\"occurredAt\":\"2026-12-03T11:59:59Z\",\"showtimeId\":\"1\"}";

    private PartnerEventService events;
    private PartnerRepository repository;
    private PartnerEventRepository eventRepository;
    private PartnerEventForwarder forwarder;
    private PartnerService partners;
    private MockMvc mvc;

    @Before
    public void setUp() {
        events = new PartnerEventService();
        repository = mock(PartnerRepository.class);
        eventRepository = mock(PartnerEventRepository.class);
        forwarder = mock(PartnerEventForwarder.class);
        PartnerCredentials credentials = new PartnerCredentials();
        credentials.getWebhookSecrets().put("CINE-DEMO", SECRET);
        ReflectionTestUtils.setField(events, "partnerRepository", repository);
        ReflectionTestUtils.setField(events, "eventRepository", eventRepository);
        ReflectionTestUtils.setField(events, "forwarder", forwarder);
        ReflectionTestUtils.setField(events, "credentials", credentials);
        ReflectionTestUtils.setField(events, "objectMapper", new ObjectMapper());
        ReflectionTestUtils.setField(events, "clock", Clock.fixed(NOW, ZoneOffset.UTC));
        ReflectionTestUtils.setField(events, "toleranceSeconds", 300L);
        PartnerEntity partner = PartnerEntity.register("CINE-DEMO", "Cine Demo", BaseUrl.of("http://localhost:33010"),
                ConnectorType.SIMULATOR);
        ReflectionTestUtils.setField(partner, "id", 1L);
        ReflectionTestUtils.setField(partner, "publicId", "00000000-0000-4000-8000-000000000001");
        when(repository.findByCode("CINE-DEMO")).thenReturn(Optional.of(partner));
        when(eventRepository.findByPartnerIdAndEventId(anyLong(), any())).thenReturn(Optional.empty());
        when(eventRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        PartnerEventController eventController = new PartnerEventController();
        eventController.service = events;
        PartnerController partnerController = new PartnerController();
        partnerController.service = partners = mock(PartnerService.class);
        mvc = MockMvcBuilders.standaloneSetup(eventController, partnerController)
                .addPlaceholderValue("api.prefix", API)
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private ResultActions send(String partnerCode, String timestamp, String signature, String body) throws Exception {
        org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request = post(EVENTS)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body.getBytes(StandardCharsets.UTF_8));
        if (partnerCode != null) {
            request.header("X-Partner-Code", partnerCode);
        }
        if (timestamp != null) {
            request.header("X-Timestamp", timestamp);
        }
        if (signature != null) {
            request.header("X-Signature", signature);
        }
        return mvc.perform(request);
    }

    private static String sign(String timestamp, String body) {
        return WebhookSignatureVerifier.sign(SECRET, timestamp, body.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void signedEventIsAccepted() throws Exception {
        send("CINE-DEMO", TS, sign(TS, BODY), BODY)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.eventId").value("ev-9"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        verify(forwarder).forwardAsync(any());
    }

    @Test
    public void repeatedEventIsOkWithoutProcessing() throws Exception {
        when(eventRepository.findByPartnerIdAndEventId(1L, "ev-9"))
                .thenReturn(Optional.of(mock(PartnerEventEntity.class)));
        send("CINE-DEMO", TS, sign(TS, BODY), BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"));
        verifyZeroInteractions(forwarder);
    }

    @Test
    public void missingOrInvalidSignature() throws Exception {
        send("CINE-DEMO", TS, null, BODY).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value(8010));
        send("CINE-DEMO", TS, "sha256=00", BODY).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value(8010));
        /*body changed after signing (one space added)*/
        send("CINE-DEMO", TS, sign(TS, BODY), BODY.replace(",\"showtimeId\"", ", \"showtimeId\""))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value(8010));
    }

    @Test
    public void replayOutOfTheWindow() throws Exception {
        String old = String.valueOf(NOW.getEpochSecond() - 600);
        send("CINE-DEMO", old, sign(old, BODY), BODY)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(8011));
    }

    @Test
    public void withoutPartnerCodeOrForAnotherPartner() throws Exception {
        send(null, TS, sign(TS, BODY), BODY).andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value(8008));
        String other = BODY.replace("\"showtimeId\"", "\"partnerId\":\"00000000-0000-4000-8000-000000000002\",\"showtimeId\"");
        send("CINE-DEMO", TS, sign(TS, other), other)
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value(8008));
    }

    @Test
    public void invalidEvent() throws Exception {
        String unknown = BODY.replace("SHOWTIME_CANCELED", "SOMETHING_ELSE");
        send("CINE-DEMO", TS, sign(TS, unknown), unknown)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(8009));
    }

    @Test
    public void reservationPassesTheIdempotencyKeyOn() throws Exception {
        ReservationDto dto = new ReservationDto();
        dto.setCode("r-1");
        dto.setStatus("RESERVED");
        when(partners.reserve(any(), eq("00000000-0000-4000-8000-000000000001"), any(), eq(IdempotencyKey.of("order-7")))).thenReturn(dto);

        mvc.perform(post(API + "/partners/00000000-0000-4000-8000-000000000001/reservations").header("Idempotency-Key", "order-7")
                .contentType(MediaType.APPLICATION_JSON).content("{\"showtimeId\":\"1\",\"seats\":[\"A1\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("r-1"));

        mvc.perform(post(API + "/partners/00000000-0000-4000-8000-000000000001/reservations").header("Idempotency-Key", "bad key")
                .contentType(MediaType.APPLICATION_JSON).content("{\"showtimeId\":\"1\",\"seats\":[\"A1\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(8000));
    }

    private static final String PAID = "{\"eventId\":\"ev-10\",\"type\":\"CHARGE_PAID\","
            + "\"occurredAt\":\"2026-12-03T11:59:59Z\",\"showtimeId\":\"1\",\"reservationCode\":\"r-1\","
            + "\"charge\":{\"chargeId\":\"c-1\",\"method\":\"PIX\",\"amount\":50.00,\"transactionId\":\"TX-1\","
            + "\"paidAt\":\"2026-12-03T11:59:58Z\",\"invoiceNumber\":\"NFP-1\"}}";

    /*spec 026: the proof of payment is stored and forwarded; no personal data in the event*/
    @Test
    public void chargePaidEventKeepsTheProofOfPayment() throws Exception {
        send("CINE-DEMO", TS, sign(TS, PAID), PAID)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        org.mockito.ArgumentCaptor<PartnerEventEntity> saved = org.mockito.ArgumentCaptor.forClass(PartnerEventEntity.class);
        verify(eventRepository).save(saved.capture());
        assertEquals(PartnerEventType.CHARGE_PAID, saved.getValue().getType());
        assertEquals("c-1", saved.getValue().getChargeId());
        assertEquals(ChargeMethod.PIX, saved.getValue().getChargeMethod());
        assertEquals("TX-1", saved.getValue().getTransactionId());
        assertEquals(java.time.LocalDateTime.of(2026, 12, 3, 11, 59, 58), saved.getValue().getPaidAt());
        assertEquals("NFP-1", saved.getValue().getInvoiceNumber());
    }

    @Test
    public void invalidChargeEvents() throws Exception {
        String[] invalid = {
                PAID.replace(",\"charge\":{\"chargeId\":\"c-1\",\"method\":\"PIX\",\"amount\":50.00,"
                        + "\"transactionId\":\"TX-1\",\"paidAt\":\"2026-12-03T11:59:58Z\",\"invoiceNumber\":\"NFP-1\"}", ""),
                PAID.replace("\"transactionId\":\"TX-1\",", ""),
                PAID.replace("\"method\":\"PIX\"", "\"method\":\"BOLETO\""),
                PAID.replace("\"paidAt\":\"2026-12-03T11:59:58Z\"", "\"paidAt\":\"yesterday\""),
                PAID.replace("CHARGE_PAID", "INVOICE_ISSUED").replace(",\"invoiceNumber\":\"NFP-1\"", ""),
                PAID.replace("CHARGE_PAID", "INVOICE_CANCELED").replace(",\"invoiceNumber\":\"NFP-1\"", ""),
                PAID.replace(",\"reservationCode\":\"r-1\"", "")};
        for (String body : invalid) {
            send("CINE-DEMO", TS, sign(TS, body), body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value(8009));
        }
        verifyZeroInteractions(forwarder);
    }

    @Test
    public void chargeRefusedNeedsOnlyTheChargeId() throws Exception {
        String refused = "{\"eventId\":\"ev-11\",\"type\":\"CHARGE_REFUSED\",\"occurredAt\":\"2026-12-03T11:59:59Z\","
                + "\"showtimeId\":\"1\",\"reservationCode\":\"r-1\",\"charge\":{\"chargeId\":\"c-1\"}}";
        send("CINE-DEMO", TS, sign(TS, refused), refused).andExpect(status().isAccepted());
    }

    /*spec 018, R4: the partner canceled the invoice of a refunded charge*/
    @Test
    public void invoiceCanceledIsAcceptedWithTheInvoiceNumber() throws Exception {
        String canceled = "{\"eventId\":\"ev-12\",\"type\":\"INVOICE_CANCELED\",\"occurredAt\":\"2026-12-03T11:59:59Z\","
                + "\"showtimeId\":\"1\",\"reservationCode\":\"r-1\",\"charge\":{\"chargeId\":\"c-1\",\"invoiceNumber\":\"NFP-1\"}}";
        send("CINE-DEMO", TS, sign(TS, canceled), canceled).andExpect(status().isAccepted());
        org.mockito.ArgumentCaptor<PartnerEventEntity> saved = org.mockito.ArgumentCaptor.forClass(PartnerEventEntity.class);
        verify(eventRepository).save(saved.capture());
        assertEquals(PartnerEventType.INVOICE_CANCELED, saved.getValue().getType());
        assertEquals("c-1", saved.getValue().getChargeId());
        assertEquals("NFP-1", saved.getValue().getInvoiceNumber());
    }

    @Test
    public void chargeRoutesOfTheReservation() throws Exception {
        String partnerPath = API + "/partners/00000000-0000-4000-8000-000000000001/reservations/r-1/charge";
        ChargeDto charge = new ChargeDto();
        charge.setChargeId("c-1");
        charge.setStatus("PENDING");
        when(partners.requestCharge(any(), eq("00000000-0000-4000-8000-000000000001"), eq("r-1"), any())).thenReturn(charge);
        when(partners.charge(any(), any(), eq("r-1"))).thenReturn(charge);
        when(partners.refundCharge(any(), any(), eq("r-1"))).thenReturn(charge);

        mvc.perform(post(partnerPath).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":50.00,\"method\":\"PIX\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.chargeId").value("c-1"));
        mvc.perform(post(partnerPath).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":0,\"method\":\"PIX\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(8000));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(partnerPath))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(post(partnerPath + "/refund"))
                .andExpect(status().isOk());
        when(partners.refundCharge(any(), any(), eq("r-1"))).thenThrow(new ApiException(ApiError.CHARGE_NOT_REFUNDABLE));
        mvc.perform(post(partnerPath + "/refund"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(8016));
    }
}
