package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.domain.ChargeId;
import com.huntercodexs.cinegate.order.domain.ChargeMethod;
import com.huntercodexs.cinegate.order.domain.InvoiceNumber;
import com.huntercodexs.cinegate.order.domain.PartnerCharge;
import com.huntercodexs.cinegate.order.dto.integration.IntegrationChargeDto;
import com.huntercodexs.cinegate.order.dto.integration.IntegrationChargeRequestDto;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiErrorDto;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.dto.integration.IntegrationReservationDto;
import com.huntercodexs.cinegate.order.dto.integration.IntegrationReservationRequestDto;
import com.huntercodexs.cinegate.order.dto.integration.IntegrationShowtimeDto;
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
 * Showtimes and seat reservations of the partners, always through CINEGATE-PARTNER-INTEGRATION (via ROUTER).
 */
@Slf4j
@Component
public class PartnerIntegrationClient {

    static final String PARTNER_PATH = "/huntercodexs/api/v1/cinegate/partners/{partnerId}";
    static final String SHOWTIME_PATH = PARTNER_PATH + "/showtimes/{showtimeId}";
    static final String RESERVATIONS_PATH = PARTNER_PATH + "/reservations";
    static final String RELEASE_PATH = RESERVATIONS_PATH + "/{code}/release";
    static final String CHARGE_PATH = RESERVATIONS_PATH + "/{code}/charge";
    static final String REFUND_PATH = CHARGE_PATH + "/refund";
    private static final String RESERVED = "RESERVED";

    /*CINEGATE-PARTNER-INTEGRATION error codes that mean something to the order; any other is an integration failure*/
    private static final Map<Integer, ApiError> ERRORS = new HashMap<>();

    static {
        ERRORS.put(8001, ApiError.PARTNER_NOT_FOUND);
        ERRORS.put(8002, ApiError.SHOWTIME_NOT_FOUND);
        ERRORS.put(8003, ApiError.SEAT_UNAVAILABLE);
        ERRORS.put(8006, ApiError.SEAT_NOT_FOUND);
        /*confirm/release of a reservation that no longer exists or expired in the partner*/
        ERRORS.put(8004, ApiError.RESERVATION_EXPIRED);
        ERRORS.put(8005, ApiError.RESERVATION_EXPIRED);
        /*spec 026: charge of a reservation*/
        ERRORS.put(8014, ApiError.CHARGE_NOT_FOUND);
        ERRORS.put(8015, ApiError.RESERVATION_EXPIRED);
        ERRORS.put(8016, ApiError.CHARGE_NOT_REFUNDABLE);
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    RouterClient routerClient;

    public Showtime showtime(PartnerId partnerId, ShowtimeId showtimeId) {
        IntegrationShowtimeDto dto = call(() -> routerClient.exchange(HttpMethod.GET, SHOWTIME_PATH, null,
                IntegrationShowtimeDto.class, partnerId.value(), showtimeId.value()).getBody());
        return translate(() -> new Showtime(ShowtimeId.of(dto.getId()), dto.getMovieTitle(), dto.getStartsAt(),
                dto.getEndsAt(), dto.getSeats() == null ? 0 : dto.getSeats().size(), availableSeats(dto),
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

    private static int availableSeats(IntegrationShowtimeDto dto) {
        return dto.getSeats() == null ? 0
                : (int) dto.getSeats().stream().filter(seat -> "AVAILABLE".equals(seat.getStatus())).count();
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

    /**
     * Spec 026: asks the partner to charge the reservation (one charge per reservation: asking again returns it).
     * Only reservation code, amount, method and deadline go to the partner. Reservation no longer held -> 5013.
     */
    public PartnerCharge requestCharge(PartnerId partnerId, ReservationCode code, Money amount, ChargeMethod method,
                                       LocalDateTime expiresAt) {
        IntegrationChargeRequestDto request = new IntegrationChargeRequestDto(amount.amount(), method.name(),
                expiresAt == null ? null : DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(expiresAt));
        IntegrationChargeDto dto = call(() -> routerClient.exchange(HttpMethod.POST, CHARGE_PATH, request,
                IntegrationChargeDto.class, partnerId.value(), code.value()).getBody());
        return charge(dto);
    }

    /** Current state of the charge in the partner (reconciliation). No charge -> 5023. */
    public PartnerCharge charge(PartnerId partnerId, ReservationCode code) {
        return charge(call(() -> routerClient.exchange(HttpMethod.GET, CHARGE_PATH, null, IntegrationChargeDto.class,
                partnerId.value(), code.value()).getBody()));
    }

    /** Asks the partner to refund the paid charge. Idempotent. Not paid -> 5024. */
    public PartnerCharge refundCharge(PartnerId partnerId, ReservationCode code) {
        return charge(call(() -> routerClient.exchange(HttpMethod.POST, REFUND_PATH, null, IntegrationChargeDto.class,
                partnerId.value(), code.value()).getBody()));
    }

    private static PartnerCharge charge(IntegrationChargeDto dto) {
        return translate(() -> new PartnerCharge(ChargeId.of(dto.getChargeId()),
                PartnerCharge.Status.valueOf(dto.getStatus()),
                dto.getMethod() == null ? null : ChargeMethod.valueOf(dto.getMethod()),
                dto.getCheckoutUrl(), dto.getPixQrCode(), dto.getExpiresAt(), dto.getTransactionId(), dto.getPaidAt(),
                dto.getInvoiceNumber() == null ? null : InvoiceNumber.of(dto.getInvoiceNumber()),
                dto.getInvoiceCanceledAt()));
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
            log.error("CINEGATE-PARTNER-INTEGRATION returned " + e.getStatusCode().value() + ": "
                    + e.getResponseBodyAsString());
            throw new ApiException(ApiError.PARTNER_INTEGRATION_FAIL);
        } catch (RestClientException e) {
            log.error("CINEGATE-PARTNER-INTEGRATION request failed: " + e.getMessage());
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
            log.error("Unexpected CINEGATE-PARTNER-INTEGRATION response: " + e.getMessage());
            throw new ApiException(ApiError.PARTNER_INTEGRATION_FAIL);
        }
    }
}
