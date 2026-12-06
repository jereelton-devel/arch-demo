package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.*;
import com.huntercodexs.cinegate.order.dto.integration.*;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;

import static com.huntercodexs.cinegate.order.OrderFixtures.uuid;
import static org.junit.Assert.*;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class PartnerIntegrationClientTest {

    private static final SeatSelection SEATS = SeatSelection.of(Arrays.asList("F7"));

    private PartnerIntegrationClient client;
    private RouterClient routerClient;

    @Before
    public void setUp() {
        routerClient = mock(RouterClient.class);
        client = new PartnerIntegrationClient();
        client.routerClient = routerClient;
    }

    private void reserveAnswers(Exception error) {
        when(routerClient.exchangeWithHeaders(any(), eq(HttpMethod.POST), eq(PartnerIntegrationClient.RESERVATIONS_PATH),
                any(), eq(IntegrationReservationDto.class), any())).thenThrow(error);
    }

    private static HttpClientErrorException error(HttpStatus status, int errorCode) {
        String body = "{\"errorCode\":" + errorCode + ",\"message\":\"x\"}";
        return new HttpClientErrorException(status, status.getReasonPhrase(), new HttpHeaders(),
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    @Test
    public void reserveTranslatesTheReservation() {
        IntegrationReservationDto dto = new IntegrationReservationDto();
        dto.setCode("abc");
        dto.setSeats(Arrays.asList("F7"));
        dto.setExpiresAt(LocalDateTime.of(2026, 12, 3, 12, 10));
        ArgumentCaptor<HttpHeaders> headers = ArgumentCaptor.forClass(HttpHeaders.class);
        when(routerClient.exchangeWithHeaders(headers.capture(), eq(HttpMethod.POST),
                eq(PartnerIntegrationClient.RESERVATIONS_PATH), any(), eq(IntegrationReservationDto.class), any()))
                .thenReturn(ResponseEntity.ok(dto));

        Reservation reservation = client.reserve(PartnerId.of(uuid(1)), ShowtimeId.of("1"), SEATS, OrderKey.of("key-1"));

        assertEquals(new Reservation(ReservationCode.of("abc"), SEATS, LocalDateTime.of(2026, 12, 3, 12, 10)), reservation);
        assertEquals("key-1", headers.getValue().getFirst("Idempotency-Key"));
    }

    @Test
    public void showtimeBringsTicketTypesAndReservedSeats() {
        IntegrationShowtimeDto dto = new IntegrationShowtimeDto();
        dto.setId("1");
        dto.setMovieTitle("Filme");
        dto.setStartsAt(LocalDateTime.of(2026, 12, 4, 19, 0));
        dto.setPrice(new BigDecimal("32"));
        dto.setTicketTypes(Arrays.asList(new IntegrationTicketTypeDto("INTEIRA", "Inteira", new BigDecimal("32")),
                new IntegrationTicketTypeDto("MEIA_IDOSO", "Meia idoso", new BigDecimal("16"))));
        dto.setSeats(Arrays.asList(new IntegrationSeatDto("F7", "RESERVED"), new IntegrationSeatDto("F8", "AVAILABLE"),
                new IntegrationSeatDto("F9", "SOLD")));
        when(routerClient.exchange(eq(HttpMethod.GET), eq(PartnerIntegrationClient.SHOWTIME_PATH), any(),
                eq(IntegrationShowtimeDto.class), any(), any())).thenReturn(ResponseEntity.ok(dto));

        Showtime showtime = client.showtime(PartnerId.of(uuid(1)), ShowtimeId.of("1"));

        assertEquals(2, showtime.getTicketTypes().size());
        assertEquals(Money.of("16"), showtime.ticketType(TicketTypeCode.of("MEIA_IDOSO")).get().getPrice());
        assertTrue(showtime.holds(SeatSelection.of(Arrays.asList("F7"))));
        assertFalse(showtime.holds(SeatSelection.of(Arrays.asList("F7", "F8"))));
    }

    @Test
    public void integrationErrorsAreTranslated() {
        expect(error(HttpStatus.CONFLICT, 8003), 5006);
        expect(error(HttpStatus.NOT_FOUND, 8001), 5003);
        expect(error(HttpStatus.NOT_FOUND, 8002), 5004);
        expect(error(HttpStatus.UNPROCESSABLE_ENTITY, 8006), 5005);
        expect(error(HttpStatus.NOT_FOUND, 8004), 5013);
        expect(error(HttpStatus.CONFLICT, 8005), 5013);
        expect(error(HttpStatus.BAD_GATEWAY, 8007), 5009);
        expect(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE), 5009);
    }

    private void expect(Exception error, int errorCode) {
        setUp();
        reserveAnswers(error);
        try {
            client.reserve(PartnerId.of(uuid(1)), ShowtimeId.of("1"), SEATS, OrderKey.of("k"));
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }
}
