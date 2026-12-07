package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnersimulator.config.security.ApiKeyInterceptor;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.demo.DemoSettings;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultInterceptor;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultRegistry;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import com.huntercodexs.cinegate.partnersimulator.event.PartnerEvents;
import com.huntercodexs.cinegate.partnersimulator.event.PlatformNotifier;
import com.huntercodexs.cinegate.partnersimulator.service.ChargeService;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import com.huntercodexs.cinegate.partnersimulator.service.ShowtimeService;
import com.jayway.jsonpath.JsonPath;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the partner charge (spec 026): routes the platform calls (charge, read, refund) and the demo
 * checkout (pay, invoice), with the real ChargeService and in-memory repositories.
 */
public class ChargeFlowTest {

    private static final String API = "/partner-simulator/api";
    private static final String KEY = "test-api-key";
    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final String PIX = "{\"amount\":50.00,\"method\":\"PIX\"}";

    private MockMvc mvc;
    private ReservationEntity reservation;
    private PartnerEvents events;
    private final AtomicReference<ChargeEntity> stored = new AtomicReference<>();

    @Before
    public void setUp() {
        LocalDateTime now = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);
        ShowtimeEntity showtime = ShowtimeEntity.create("Filme", "Sala 1", now.plusDays(1), Money.of("30"),
                RoomLayout.of(2, 2));
        ReflectionTestUtils.setField(showtime, "id", 1L);
        reservation = ReservationEntity.reserve(showtime, SeatSelection.of(Collections.singletonList("A1")), now,
                now.plusMinutes(10), null);

        ChargeService charges = new ChargeService();
        ReservationRepository reservations = mock(ReservationRepository.class);
        ChargeRepository chargeRepository = mock(ChargeRepository.class);
        events = mock(PartnerEvents.class);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        ReflectionTestUtils.setField(charges, "reservationRepository", reservations);
        ReflectionTestUtils.setField(charges, "chargeRepository", chargeRepository);
        ReflectionTestUtils.setField(charges, "events", events);
        ReflectionTestUtils.setField(charges, "clock", clock);
        when(reservations.findByCode(any())).thenAnswer(call ->
                Optional.of(reservation).filter(r -> r.getCode().equals(call.getArgument(0))));
        when(chargeRepository.save(any())).thenAnswer(call -> {
            stored.set(call.getArgument(0));
            return call.getArgument(0);
        });
        when(chargeRepository.findByReservation(any())).thenAnswer(call -> Optional.ofNullable(stored.get()));
        when(chargeRepository.findByChargeId(any())).thenAnswer(call -> Optional.ofNullable(stored.get())
                .filter(charge -> charge.getChargeId().equals(call.getArgument(0))));

        ReservationController reservationController = new ReservationController();
        reservationController.service = mock(ReservationService.class);
        reservationController.charges = charges;
        DemoController demo = new DemoController();
        demo.showtimes = mock(ShowtimeService.class);
        demo.reservations = mock(ReservationService.class);
        demo.charges = charges;
        demo.faults = new FaultRegistry();
        demo.settings = new DemoSettings(10);
        demo.notifier = mock(PlatformNotifier.class);
        demo.clock = clock;
        demo.enabled = true;

        mvc = MockMvcBuilders.standaloneSetup(reservationController, demo)
                .addPlaceholderValue("api.prefix", API)
                .addMappedInterceptors(new String[]{API + "/**"}, new ApiKeyInterceptor(KEY))
                .addMappedInterceptors(new String[]{API + "/**"}, new FaultInterceptor(demo.faults, API))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String chargePath() {
        return API + "/reservations/" + reservation.getCode().value() + "/charge";
    }

    private String charge(String body) throws Exception {
        String response = mvc.perform(json(post(chargePath()), body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.chargeId");
    }

    @Test
    public void chargeNeedsTheApiKeyAndAValidBody() throws Exception {
        mvc.perform(post(chargePath()).contentType(MediaType.APPLICATION_JSON).content(PIX))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(9005));
        mvc.perform(json(post(chargePath()), "{\"amount\":50.00,\"method\":\"BOLETO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        mvc.perform(json(post(API + "/reservations/unknown/charge"), PIX))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(9004));
    }

    @Test
    public void pixChargePaidRefundedAndRead() throws Exception {
        String chargeId = charge(PIX);
        mvc.perform(json(post(chargePath()), "{\"amount\":50.00,\"method\":\"CREDIT_CARD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.chargeId").value(chargeId))
                .andExpect(jsonPath("$.method").value("PIX"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.expiresAt").exists());

        mvc.perform(json(post(API + "/demo/charges/" + chargeId + "/pay"), "{\"outcome\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.transactionId").exists())
                .andExpect(jsonPath("$.invoiceNumber").exists());
        mvc.perform(json(post(API + "/demo/charges/" + chargeId + "/pay"), "{\"outcome\":\"APPROVED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9017));

        mvc.perform(post(chargePath() + "/refund").header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));
        mvc.perform(get(chargePath()).header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"))
                .andExpect(jsonPath("$.refundedAt").exists())
                .andExpect(jsonPath("$.invoiceCanceledAt").exists());
        /*CHARGE_PAID, CHARGE_REFUNDED and INVOICE_CANCELED (spec 018, R4)*/
        verify(events, times(3)).publishAfterCommit(any());
    }

    @Test
    public void cardChargeRefusedAndRefundOfUnpaid() throws Exception {
        String chargeId = charge("{\"amount\":50.00,\"method\":\"CREDIT_CARD\"}");
        mvc.perform(post(chargePath() + "/refund").header("X-Api-Key", KEY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9015));
        mvc.perform(json(post(API + "/demo/charges/" + chargeId + "/pay"), "{\"outcome\":\"REFUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUSED"));
        mvc.perform(json(post(API + "/demo/charges/" + chargeId + "/invoice"), ""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9018));
    }

    @Test
    public void unknownChargeAndInvalidOutcome() throws Exception {
        mvc.perform(get(chargePath()).header("X-Api-Key", KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(9013));
        mvc.perform(json(post(API + "/demo/charges/nope/pay"), "{\"outcome\":\"APPROVED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(9013));
        mvc.perform(json(post(API + "/demo/charges/nope/pay"), "{\"outcome\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
    }

    @Test
    public void injectedFaultsOnTheChargeOperations() throws Exception {
        mvc.perform(json(put(API + "/demo/faults"), "{\"operation\":\"CHARGE\",\"mode\":\"REJECT\"}"))
                .andExpect(status().isOk());
        mvc.perform(json(post(chargePath()), PIX))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9014));
        mvc.perform(json(put(API + "/demo/faults"), "{\"operation\":\"CHARGE_STATUS\",\"mode\":\"ERROR\"}"))
                .andExpect(status().isOk());
        mvc.perform(get(chargePath()).header("X-Api-Key", KEY))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errorCode").value(9012));
    }
}
