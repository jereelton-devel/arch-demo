package com.huntercodexs.archdemo.order.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.archdemo.order.config.error.ApiError;
import com.huntercodexs.archdemo.order.config.error.ApiErrorDto;
import com.huntercodexs.archdemo.order.config.error.ApiException;
import com.huntercodexs.archdemo.order.config.router.RouterClient;
import com.huntercodexs.archdemo.order.domain.*;
import com.huntercodexs.archdemo.order.dto.integration.IntegrationReservationDto;
import com.huntercodexs.archdemo.order.dto.integration.IntegrationReservationRequestDto;
import com.huntercodexs.archdemo.order.dto.integration.IntegrationShowtimeDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Showtimes and seat reservations of the partners, always through SERVICE-PARTNER-INTEGRATION (via ROUTER).
 */
@Slf4j
@Component
public class PartnerIntegrationClient {

    static final String PARTNER_PATH = "/huntercodexs/arch-demo/service-partner-integration/api/partners/{partnerId}";
    static final String SHOWTIME_PATH = PARTNER_PATH + "/showtimes/{showtimeId}";
    static final String RESERVATIONS_PATH = PARTNER_PATH + "/reservations";
    static final String RELEASE_PATH = RESERVATIONS_PATH + "/{code}/release";
    static final String CONFIRM_PATH = RESERVATIONS_PATH + "/{code}/confirm";
    private static final String RESERVED = "RESERVED";

    /*SERVICE-PARTNER-INTEGRATION error codes that mean something to the order; any other is an integration failure*/
    private static final Map<Integer, ApiError> ERRORS = new HashMap<>();

    static {
        ERRORS.put(8001, ApiError.PARTNER_NOT_FOUND);
        ERRORS.put(8002, ApiError.SHOWTIME_NOT_FOUND);
        ERRORS.put(8003, ApiError.SEAT_UNAVAILABLE);
        ERRORS.put(8006, ApiError.SEAT_NOT_FOUND);
        /*confirm/release of a reservation that no longer exists or expired in the partner*/
        ERRORS.put(8004, ApiError.RESERVATION_EXPIRED);
        ERRORS.put(8005, ApiError.RESERVATION_EXPIRED);
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    RouterClient routerClient;

    public Showtime showtime(PartnerId partnerId, ShowtimeId showtimeId) {
        IntegrationShowtimeDto dto = call(() -> routerClient.exchange(HttpMethod.GET, SHOWTIME_PATH, null,
                IntegrationShowtimeDto.class, partnerId.value(), showtimeId.value()).getBody());
        return translate(() -> new Showtime(ShowtimeId.of(dto.getId()), dto.getMovieTitle(), dto.getStartsAt(),
                Money.of(dto.getPrice()), ticketTypes(dto), reservedSeats(dto)));
    }

    /** The order key is the Idempotency-Key of the reservation: a retry returns the same reservation. */
    public Reservation reserve(PartnerId partnerId, ShowtimeId showtimeId, SeatSelection seats, OrderKey orderKey) {
        IntegrationReservationRequestDto request = new IntegrationReservationRequestDto(showtimeId.value(), seats.values());
        HttpHeaders headers = new HttpHeaders();
        headers.set(OrderKey.HEADER, orderKey.value());
        IntegrationReservationDto dto = call(() -> routerClient.exchangeWithHeaders(headers, HttpMethod.POST,
                RESERVATIONS_PATH, request, IntegrationReservationDto.class, partnerId.value()).getBody());
        return translate(() -> new Reservation(ReservationCode.of(dto.getCode()), SeatSelection.of(dto.getSeats()),
                dto.getExpiresAt()));
    }

    private static List<TicketType> ticketTypes(IntegrationShowtimeDto dto) {
        if (dto.getTicketTypes() == null) {
            return Collections.emptyList();
        }
        return dto.getTicketTypes().stream()
                .map(type -> new TicketType(TicketTypeCode.of(type.getCode()), type.getLabel(), Money.of(type.getPrice())))
                .collect(Collectors.toList());
    }

    private static Set<SeatCode> reservedSeats(IntegrationShowtimeDto dto) {
        if (dto.getSeats() == null) {
            return Collections.emptySet();
        }
        return dto.getSeats().stream()
                .filter(seat -> RESERVED.equals(seat.getStatus()))
                .map(seat -> SeatCode.of(seat.getCode()))
                .collect(Collectors.toSet());
    }

    public void confirm(PartnerId partnerId, ReservationCode code) {
        call(() -> routerClient.exchange(HttpMethod.POST, CONFIRM_PATH, null, String.class,
                partnerId.value(), code.value()).getBody());
    }

    public void release(PartnerId partnerId, ReservationCode code) {
        call(() -> routerClient.exchange(HttpMethod.POST, RELEASE_PATH, null, String.class,
                partnerId.value(), code.value()).getBody());
    }

    private static <T> T call(Supplier<T> request) {
        try {
            T body = request.get();
            if (body == null) {
                throw new ApiException(ApiError.PARTNER_INTEGRATION_FAIL);
            }
            return body;
        } catch (HttpStatusCodeException e) {
            ApiError error = ERRORS.get(errorCode(e.getResponseBodyAsString()));
            if (error != null) {
                throw new ApiException(error);
            }
            log.error("SERVICE-PARTNER-INTEGRATION returned " + e.getStatusCode().value() + ": "
                    + e.getResponseBodyAsString());
            throw new ApiException(ApiError.PARTNER_INTEGRATION_FAIL);
        } catch (RestClientException e) {
            log.error("SERVICE-PARTNER-INTEGRATION request failed: " + e.getMessage());
            throw new ApiException(ApiError.PARTNER_INTEGRATION_FAIL);
        }
    }

    private static Integer errorCode(String body) {
        try {
            return JSON.readValue(body, ApiErrorDto.class).getErrorCode();
        } catch (IOException e) {
            return null;
        }
    }

    private static <T> T translate(Supplier<T> translation) {
        try {
            return translation.get();
        } catch (IllegalArgumentException | NullPointerException e) {
            log.error("Unexpected SERVICE-PARTNER-INTEGRATION response: " + e.getMessage());
            throw new ApiException(ApiError.PARTNER_INTEGRATION_FAIL);
        }
    }
}
