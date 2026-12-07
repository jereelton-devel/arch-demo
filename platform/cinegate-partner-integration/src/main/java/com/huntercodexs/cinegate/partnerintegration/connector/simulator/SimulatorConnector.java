package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import com.huntercodexs.cinegate.partnerintegration.config.error.ApiError;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.config.partner.PartnerCredentials;
import com.huntercodexs.cinegate.partnerintegration.connector.PartnerConnector;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Connector for CINEGATE-PARTNER-SIMULATOR (numeric showtime ids, header X-Api-Key, Idempotency-Key on reserve).
 */
@Slf4j
@Component
public class SimulatorConnector implements PartnerConnector {

    static final String SHOWTIMES = "/partner-simulator/api/showtimes";
    static final String RESERVATIONS = "/partner-simulator/api/reservations";
    static final String API_KEY_HEADER = "X-Api-Key";

    private final RestTemplate restTemplate;
    private final PartnerCredentials credentials;

    @Autowired
    public SimulatorConnector(RestTemplateBuilder builder, PartnerCredentials credentials,
                              @Value("${partner.connect-timeout-ms}") int connectTimeoutMs,
                              @Value("${partner.read-timeout-ms}") int readTimeoutMs) {
        this(builder.setConnectTimeout(connectTimeoutMs).setReadTimeout(readTimeoutMs).build(), credentials);
    }

    SimulatorConnector(RestTemplate restTemplate, PartnerCredentials credentials) {
        this.restTemplate = restTemplate;
        this.credentials = credentials;
    }

    @Override
    public ConnectorType type() {
        return ConnectorType.SIMULATOR;
    }

    @Override
    public List<Showtime> showtimes(PartnerEntity partner) {
        SimulatorShowtimeDto[] showtimes = call(partner, HttpMethod.GET, SHOWTIMES, null, null,
                SimulatorShowtimeDto[].class, ApiError.PARTNER_FAIL, ApiError.PARTNER_FAIL);
        return translate(() -> Arrays.stream(showtimes).map(SimulatorConnector::toShowtime).collect(Collectors.toList()));
    }

    @Override
    public Showtime showtime(PartnerEntity partner, ShowtimeId showtimeId) {
        SimulatorShowtimeDto showtime = call(partner, HttpMethod.GET, SHOWTIMES + "/" + numeric(showtimeId), null, null,
                SimulatorShowtimeDto.class, ApiError.SHOWTIME_NOT_FOUND, ApiError.PARTNER_FAIL);
        return translate(() -> toShowtime(showtime));
    }

    @Override
    public Reservation reserve(PartnerEntity partner, ShowtimeId showtimeId, SeatSelection seats, IdempotencyKey key) {
        SimulatorReservationRequestDto request = new SimulatorReservationRequestDto(numeric(showtimeId), seats.values());
        return reservation(call(partner, HttpMethod.POST, RESERVATIONS, request, key, SimulatorReservationDto.class,
                ApiError.SHOWTIME_NOT_FOUND, ApiError.SEAT_UNAVAILABLE));
    }

    @Override
    public Reservation confirm(PartnerEntity partner, ReservationCode code) {
        return reservation(call(partner, HttpMethod.POST, RESERVATIONS + "/" + code.value() + "/confirm", null, null,
                SimulatorReservationDto.class, ApiError.RESERVATION_NOT_FOUND, ApiError.INVALID_RESERVATION_STATE));
    }

    @Override
    public Reservation release(PartnerEntity partner, ReservationCode code) {
        return reservation(call(partner, HttpMethod.POST, RESERVATIONS + "/" + code.value() + "/release", null, null,
                SimulatorReservationDto.class, ApiError.RESERVATION_NOT_FOUND, ApiError.INVALID_RESERVATION_STATE));
    }

    /*spec 026: only reservation code, amount, method and deadline go to the partner (no personal data, no platform id)*/
    @Override
    public Charge requestCharge(PartnerEntity partner, ReservationCode code, ChargeRequest request) {
        SimulatorChargeRequestDto body = new SimulatorChargeRequestDto(request.getAmount().amount(),
                request.getMethod().name(), request.getExpiresAt() == null ? null
                : java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(request.getExpiresAt()));
        return charge(call(partner, HttpMethod.POST, chargePath(code), body, null, SimulatorChargeDto.class,
                ApiError.RESERVATION_NOT_FOUND, ApiError.CHARGE_NOT_ALLOWED));
    }

    @Override
    public Charge charge(PartnerEntity partner, ReservationCode code) {
        return charge(call(partner, HttpMethod.GET, chargePath(code), null, null, SimulatorChargeDto.class,
                ApiError.CHARGE_NOT_FOUND, ApiError.PARTNER_FAIL));
    }

    @Override
    public Charge refundCharge(PartnerEntity partner, ReservationCode code) {
        return charge(call(partner, HttpMethod.POST, chargePath(code) + "/refund", null, null, SimulatorChargeDto.class,
                ApiError.CHARGE_NOT_FOUND, ApiError.CHARGE_NOT_REFUNDABLE));
    }

    private static String chargePath(ReservationCode code) {
        return RESERVATIONS + "/" + code.value() + "/charge";
    }

    private static Charge charge(SimulatorChargeDto dto) {
        return translate(() -> new Charge(dto.getChargeId(), ReservationCode.of(dto.getReservationCode()),
                ChargeMethod.valueOf(dto.getMethod()), Money.of(dto.getAmount()), ChargeStatus.valueOf(dto.getStatus()),
                dto.getCheckoutUrl(), dto.getPixQrCode(), dto.getExpiresAt(), dto.getTransactionId(), dto.getPaidAt(),
                dto.getRefundedAt(), dto.getInvoiceNumber(), dto.getInvoiceCanceledAt()));
    }

    /*the simulator uses numeric ids: any other id cannot exist there*/
    private static Long numeric(ShowtimeId showtimeId) {
        try {
            return Long.valueOf(showtimeId.value());
        } catch (NumberFormatException e) {
            throw new ApiException(ApiError.SHOWTIME_NOT_FOUND);
        }
    }

    private <T> T call(PartnerEntity partner, HttpMethod method, String path, Object body, IdempotencyKey key,
                       Class<T> type, ApiError onNotFound, ApiError onConflict) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(API_KEY_HEADER, credentials.apiKeyOf(partner));
        if (key != null) {
            headers.set(IdempotencyKey.HEADER, key.value());
        }
        try {
            T response = restTemplate.exchange(partner.getBaseUrl().resolve(path), method,
                    new HttpEntity<>(body, headers), type).getBody();
            if (response == null) {
                throw new ApiException(ApiError.PARTNER_FAIL);
            }
            return response;
        } catch (HttpStatusCodeException e) {
            switch (e.getStatusCode()) {
                case NOT_FOUND:
                    throw new ApiException(onNotFound);
                case CONFLICT:
                    throw new ApiException(onConflict);
                case UNPROCESSABLE_ENTITY:
                    throw new ApiException(ApiError.SEAT_NOT_FOUND);
                default:
                    log.error("Partner " + partner.getCode() + " returned " + e.getStatusCode().value() + ": "
                            + e.getResponseBodyAsString());
                    throw new ApiException(ApiError.PARTNER_FAIL);
            }
        } catch (RestClientException e) {
            log.error("Partner " + partner.getCode() + " request failed: " + e.getMessage());
            throw new ApiException(ApiError.PARTNER_FAIL);
        }
    }

    private static Reservation reservation(SimulatorReservationDto dto) {
        return translate(() -> new Reservation(ReservationCode.of(dto.getCode()), ShowtimeId.of(dto.getShowtimeId()),
                SeatSelection.of(dto.getSeats()), ReservationStatus.valueOf(dto.getStatus()), dto.getExpiresAt()));
    }

    private static Showtime toShowtime(SimulatorShowtimeDto dto) {
        List<Seat> seats = dto.getSeats() == null ? Collections.emptyList() : dto.getSeats().stream()
                .map(seat -> new Seat(SeatCode.of(seat.getCode()), SeatStatus.valueOf(seat.getStatus()),
                        seat.getKind() == null ? null : SeatKind.valueOf(seat.getKind())))
                .collect(Collectors.toList());
        List<TicketType> ticketTypes = dto.getTicketTypes() == null ? Collections.emptyList() : dto.getTicketTypes()
                .stream()
                .map(type -> new TicketType(TicketTypeCode.of(type.getCode()), type.getLabel(), Money.of(type.getPrice())))
                .collect(Collectors.toList());
        return new Showtime(ShowtimeId.of(dto.getId()), dto.getMovieTitle(), dto.getRoom(), dto.getStartsAt(),
                dto.getEndsAt(), Money.of(dto.getPrice()), ticketTypes, seats, dto.getPosterUrl(), dto.getBannerUrl(),
                movie(dto.getMovie()));
    }

    /*spec 036, R14: the sheet is sanitized field by field; it never refuses the showtime*/
    private static MovieDetails movie(SimulatorMovieDto dto) {
        if (dto == null) {
            return null;
        }
        return MovieDetails.sanitized()
                .originalTitle(dto.getOriginalTitle())
                .synopsis(dto.getSynopsis())
                .ageRating(dto.getAgeRating())
                .contentDescriptors(dto.getContentDescriptors())
                .genres(dto.getGenres())
                .director(dto.getDirector())
                .cast(dto.getCast())
                .country(dto.getCountry())
                .releaseYear(dto.getReleaseYear())
                .distributor(dto.getDistributor())
                .trailerUrl(dto.getTrailerUrl())
                .build();
    }

    /*a response that does not fit the platform contract is a partner failure, not a client error*/
    private static <T> T translate(java.util.function.Supplier<T> translation) {
        try {
            return translation.get();
        } catch (IllegalArgumentException | NullPointerException e) {
            log.error("Unexpected partner response: " + e.getMessage());
            throw new ApiException(ApiError.PARTNER_FAIL);
        }
    }
}
