package com.huntercodexs.archdemo.partnersimulator.controller;

import com.huntercodexs.archdemo.partnersimulator.config.error.ApiError;
import com.huntercodexs.archdemo.partnersimulator.config.error.ApiException;
import com.huntercodexs.archdemo.partnersimulator.config.error.ApiExceptionHandler;
import com.huntercodexs.archdemo.partnersimulator.config.security.ApiKeyInterceptor;
import com.huntercodexs.archdemo.partnersimulator.dto.ReservationDto;
import com.huntercodexs.archdemo.partnersimulator.dto.ReservationRequestDto;
import com.huntercodexs.archdemo.partnersimulator.service.ReservationService;
import com.huntercodexs.archdemo.partnersimulator.service.ShowtimeService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of the simulated partner (spec 003): X-Api-Key, Idempotency-Key, expiration and concurrency errors,
 * box office endpoints. Services are mocked; no database.
 */
public class SimulatorFlowTest {

    private static final String API = "/partner-simulator/api";
    private static final String KEY = "test-api-key";
    private static final String RESERVE_BODY = "{\"showtimeId\":1,\"seats\":[\"A1\",\"A2\"]}";

    private ReservationService reservations;
    private ShowtimeService showtimes;
    private MockMvc mvc;

    @Before
    public void setUp() {
        ReservationController reservationController = new ReservationController();
        reservationController.service = reservations = mock(ReservationService.class);
        ShowtimeController showtimeController = new ShowtimeController();
        showtimeController.service = showtimes = mock(ShowtimeService.class);
        mvc = MockMvcBuilders.standaloneSetup(reservationController, showtimeController)
                .addPlaceholderValue("api.prefix", API)
                .addMappedInterceptors(new String[]{API + "/**"}, new ApiKeyInterceptor(KEY))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.header("X-Api-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static ReservationDto reservation(String status) {
        ReservationDto dto = new ReservationDto();
        dto.setCode("r-1");
        dto.setShowtimeId(1L);
        dto.setSeats(Arrays.asList("A1", "A2"));
        dto.setStatus(status);
        dto.setExpiresAt(LocalDateTime.of(2026, 12, 3, 12, 10));
        return dto;
    }

    @Test
    public void missingApiKeyIsRejected() throws Exception {
        mvc.perform(post(API + "/reservations").contentType(MediaType.APPLICATION_JSON).content(RESERVE_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value(9005));
        verifyZeroInteractions(reservations);
    }

    @Test
    public void reserveWithIdempotencyKey() throws Exception {
        when(reservations.reserve(any(), eq("order-10-attempt-1"))).thenReturn(reservation("RESERVED"));

        mvc.perform(json(post(API + "/reservations"), RESERVE_BODY).header("Idempotency-Key", "order-10-attempt-1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("r-1"))
                .andExpect(jsonPath("$.status").value("RESERVED"))
                .andExpect(jsonPath("$.expiresAt").exists());

        ArgumentCaptor<ReservationRequestDto> request = ArgumentCaptor.forClass(ReservationRequestDto.class);
        verify(reservations).reserve(request.capture(), eq("order-10-attempt-1"));
        assertEquals(Arrays.asList("A1", "A2"), request.getValue().getSeats());
    }

    @Test
    public void reserveWithoutIdempotencyKey() throws Exception {
        when(reservations.reserve(any(), isNull())).thenReturn(reservation("RESERVED"));
        mvc.perform(json(post(API + "/reservations"), RESERVE_BODY)).andExpect(status().isCreated());
    }

    @Test
    public void invalidIdempotencyKeyIsRejected() throws Exception {
        mvc.perform(json(post(API + "/reservations"), RESERVE_BODY).header("Idempotency-Key", "has space"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
        verifyZeroInteractions(reservations);
    }

    @Test
    public void invalidRequestIsRejected() throws Exception {
        mvc.perform(json(post(API + "/reservations"), "{\"seats\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));
    }

    @Test
    public void concurrentChangeOfTheSameSeatIsAConflict() throws Exception {
        when(reservations.reserve(any(), any()))
                .thenThrow(new ObjectOptimisticLockingFailureException("seats", 1L));
        mvc.perform(json(post(API + "/reservations"), RESERVE_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9003));
    }

    @Test
    public void reusedIdempotencyKeyIsAConflict() throws Exception {
        when(reservations.reserve(any(), any())).thenThrow(new ApiException(ApiError.IDEMPOTENCY_KEY_REUSED));
        mvc.perform(json(post(API + "/reservations"), RESERVE_BODY).header("Idempotency-Key", "k1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9008));
    }

    @Test
    public void confirmIsIdempotentAndExpiredIsAConflict() throws Exception {
        when(reservations.confirm("r-1")).thenReturn(reservation("CONFIRMED"));
        mvc.perform(post(API + "/reservations/r-1/confirm").header("X-Api-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        when(reservations.confirm("r-2")).thenThrow(new ApiException(ApiError.RESERVATION_EXPIRED));
        mvc.perform(post(API + "/reservations/r-2/confirm").header("X-Api-Key", KEY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9007));
    }

    @Test
    public void releaseAndBoxOfficeRelease() throws Exception {
        when(reservations.release("r-1")).thenReturn(reservation("RELEASED"));
        when(reservations.releaseAtBoxOffice("r-1")).thenReturn(reservation("RELEASED"));
        mvc.perform(post(API + "/reservations/r-1/release").header("X-Api-Key", KEY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RELEASED"));
        mvc.perform(post(API + "/reservations/r-1/box-office-release").header("X-Api-Key", KEY))
                .andExpect(status().isOk());
        verify(reservations).releaseAtBoxOffice("r-1");
    }

    @Test
    public void boxOfficeSaleAndShowtimeCancel() throws Exception {
        mvc.perform(json(post(API + "/showtimes/1/box-office-sales"), "{\"seats\":[\"C3\"]}"))
                .andExpect(status().isOk());
        verify(showtimes).sellAtBoxOffice(1L, Arrays.asList("C3"));

        mvc.perform(json(post(API + "/showtimes/1/box-office-sales"), "{\"seats\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(9000));

        when(showtimes.cancel(2L)).thenThrow(new ApiException(ApiError.SHOWTIME_NOT_FOUND));
        mvc.perform(post(API + "/showtimes/2/cancel").header("X-Api-Key", KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(9001));
    }

    @Test
    public void canceledShowtimeRejectsSales() throws Exception {
        when(showtimes.sellAtBoxOffice(eq(1L), any())).thenThrow(new ApiException(ApiError.SHOWTIME_CANCELED));
        mvc.perform(json(post(API + "/showtimes/1/box-office-sales"), "{\"seats\":[\"C3\"]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(9009));
    }
}
