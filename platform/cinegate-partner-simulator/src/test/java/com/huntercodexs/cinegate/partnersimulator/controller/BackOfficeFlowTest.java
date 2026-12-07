package com.huntercodexs.cinegate.partnersimulator.controller;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.cinegate.partnersimulator.config.security.ApiKeyInterceptor;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.demo.DemoSettings;
import com.huntercodexs.cinegate.partnersimulator.demo.FaultRegistry;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import com.huntercodexs.cinegate.partnersimulator.domain.SeatSelection;
import com.huntercodexs.cinegate.partnersimulator.event.PlatformNotifier;
import com.huntercodexs.cinegate.partnersimulator.service.BackOfficeService;
import com.huntercodexs.cinegate.partnersimulator.service.ChargeService;
import com.huntercodexs.cinegate.partnersimulator.service.ReservationService;
import com.huntercodexs.cinegate.partnersimulator.service.ShowtimeService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the back-office reads (spec 034): recent reservations with their charge and recent charges, behind
 * X-Api-Key and also available with the demo controls disabled.
 */
public class BackOfficeFlowTest {

    private static final String API = "/partner-simulator/api";
    private static final String KEY = "test-api-key";
    private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");

    private MockMvc mvc;
    private ReservationRepository reservations;
    private ChargeRepository chargeRepository;
    private ReservationEntity paid;
    private ReservationEntity open;
    private ChargeEntity charge;

    @Before
    public void setUp() {
        LocalDateTime now = LocalDateTime.ofInstant(NOW, ZoneOffset.UTC);
        ShowtimeEntity showtime = ShowtimeEntity.create("Filme", "Sala 1", now.plusDays(1), Money.of("25"),
                RoomLayout.of(2, 2));
        ReflectionTestUtils.setField(showtime, "id", 7L);
        paid = ReservationEntity.reserve(showtime, SeatSelection.of(Arrays.asList("A1", "A2")), now,
                now.plusMinutes(10), null);
        ReflectionTestUtils.setField(paid, "id", 1L);
        open = ReservationEntity.reserve(showtime, SeatSelection.of(Collections.singletonList("B1")), now,
                now.plusMinutes(10), null);
        ReflectionTestUtils.setField(open, "id", 2L);
        charge = ChargeEntity.request(paid, ChargeMethod.CREDIT_CARD, Money.of("50"), null, now);
        ReflectionTestUtils.setField(charge, "id", 1L);

        reservations = mock(ReservationRepository.class);
        chargeRepository = mock(ChargeRepository.class);
        when(reservations.findByShowtime_Tenant(eq("CINE-DEMO"), any(Pageable.class))).thenReturn(Arrays.asList(open, paid));
        when(reservations.findByShowtime_Id(eq(7L), any())).thenReturn(Arrays.asList(open, paid));
        when(chargeRepository.findByReservationIn(any())).thenReturn(Collections.singletonList(charge));
        when(chargeRepository.findByReservation_Showtime_Tenant(eq("CINE-DEMO"), any(Pageable.class)))
                .thenReturn(Collections.singletonList(charge));
        when(chargeRepository.findByStatusAndReservation_Showtime_Tenant(eq(ChargeStatus.PENDING), eq("CINE-DEMO"), any()))
                .thenReturn(Collections.singletonList(charge));

        ChargeService charges = new ChargeService();
        ReflectionTestUtils.setField(charges, "checkoutBaseUrl", "http://localhost:4300/checkout");
        BackOfficeService backOffice = new BackOfficeService();
        ReflectionTestUtils.setField(backOffice, "reservationRepository", reservations);
        ReflectionTestUtils.setField(backOffice, "chargeRepository", chargeRepository);
        ReflectionTestUtils.setField(backOffice, "charges", charges);

        DemoController demo = new DemoController();
        demo.showtimes = mock(ShowtimeService.class);
        demo.reservations = mock(ReservationService.class);
        demo.charges = charges;
        demo.backOffice = backOffice;
        demo.faults = new FaultRegistry();
        demo.settings = new DemoSettings(10);
        demo.notifier = mock(PlatformNotifier.class);
        demo.clock = Clock.fixed(NOW, ZoneOffset.UTC);
        /*the reads are of the partner back-office: they work with the demo controls disabled*/
        demo.enabled = false;

        mvc = MockMvcBuilders.standaloneSetup(demo)
                .addPlaceholderValue("api.prefix", API)
                .addMappedInterceptors(new String[]{API + "/**"}, new ApiKeyInterceptor(KEY))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    public void recentReservationsWithTheirCharge() throws Exception {
        mvc.perform(get(API + "/demo/reservations").header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value(open.getCode().value()))
                .andExpect(jsonPath("$[0].status").value("RESERVED"))
                .andExpect(jsonPath("$[0].charge").doesNotExist())
                .andExpect(jsonPath("$[1].movieTitle").value("Filme"))
                .andExpect(jsonPath("$[1].seats[1]").value("A2"))
                .andExpect(jsonPath("$[1].createdAt").exists())
                .andExpect(jsonPath("$[1].charge.chargeId").value(charge.getChargeId()))
                .andExpect(jsonPath("$[1].charge.checkoutUrl")
                        .value("http://localhost:4300/checkout/" + charge.getChargeId()));
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(reservations).findByShowtime_Tenant(eq("CINE-DEMO"), page.capture());
        assertEquals(BackOfficeService.DEFAULT_LIMIT, page.getValue().getPageSize());
        assertEquals(Sort.Direction.DESC, page.getValue().getSort().getOrderFor("id").getDirection());

        mvc.perform(get(API + "/demo/reservations").param("showtimeId", "7").param("limit", "999")
                        .header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        verify(reservations).findByShowtime_Id(eq(7L), page.capture());
        assertEquals(BackOfficeService.MAX_LIMIT, page.getValue().getPageSize());
    }

    @Test
    public void recentChargesByStatus() throws Exception {
        mvc.perform(get(API + "/demo/charges").header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].chargeId").value(charge.getChargeId()))
                .andExpect(jsonPath("$[0].reservationCode").value(paid.getCode().value()))
                .andExpect(jsonPath("$[0].showtimeId").value(7))
                .andExpect(jsonPath("$[0].movieTitle").value("Filme"))
                .andExpect(jsonPath("$[0].seats[0]").value("A1"))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        mvc.perform(get(API + "/demo/charges").param("status", "PENDING").header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(API + "/demo/charges").param("status", "LOST").header("X-Api-Key", KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
    }

    @Test
    public void readsNeedTheApiKey() throws Exception {
        mvc.perform(get(API + "/demo/charges"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(9005));
        mvc.perform(get(API + "/demo/reservations").header("X-Api-Key", "wrong"))
                .andExpect(status().isUnauthorized());
    }
}
