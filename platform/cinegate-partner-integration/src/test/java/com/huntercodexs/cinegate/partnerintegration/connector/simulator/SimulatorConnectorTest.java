package com.huntercodexs.cinegate.partnerintegration.connector.simulator;

import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.config.partner.PartnerCredentials;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import org.junit.Before;
import org.junit.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class SimulatorConnectorTest {

    private static final String URL = "http://localhost:33010/partner-simulator/api";

    private MockRestServiceServer server;
    private SimulatorConnector connector;
    private final PartnerEntity partner = PartnerEntity.register("CINE-DEMO", "Cine Demo",
            BaseUrl.of("http://localhost:33010"), ConnectorType.SIMULATOR);

    @Before
    public void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        server = MockRestServiceServer.createServer(restTemplate);
        PartnerCredentials credentials = new PartnerCredentials();
        credentials.getApiKeys().put("cine-demo", "secret");
        connector = new SimulatorConnector(restTemplate, credentials);
    }

    private static SeatSelection seats(String... codes) {
        return SeatSelection.of(Arrays.asList(codes));
    }

    @Test
    public void reserveSendsApiKeyAndTranslatesTheReservation() {
        server.expect(requestTo(URL + "/reservations"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Api-Key", "secret"))
                .andExpect(header("Idempotency-Key", "order-1"))
                .andExpect(content().json("{\"showtimeId\":1,\"seats\":[\"F7\",\"F8\"]}"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"code\":\"abc-1\",\"showtimeId\":1,\"seats\":[\"F7\",\"F8\"],\"status\":\"RESERVED\",\"expiresAt\":\"2026-12-03T12:10:00\"}"));

        Reservation reservation = connector.reserve(partner, ShowtimeId.of("1"), seats("F7", "F8"), IdempotencyKey.of("order-1"));

        assertEquals(ReservationCode.of("abc-1"), reservation.getCode());
        assertEquals(ShowtimeId.of("1"), reservation.getShowtimeId());
        assertEquals(seats("F7", "F8"), reservation.getSeats());
        assertEquals(ReservationStatus.RESERVED, reservation.getStatus());
        assertEquals(java.time.LocalDateTime.of(2026, 12, 3, 12, 10), reservation.getExpiresAt());
        server.verify();
    }

    @Test
    public void showtimeDetailIsTranslated() {
        server.expect(requestTo(URL + "/showtimes/2")).andRespond(withSuccess(
                "{\"id\":2,\"movieTitle\":\"Filme\",\"room\":\"Sala 2\",\"startsAt\":\"2026-12-03T21:30:00\","
                        + "\"price\":28.5,\"seats\":[{\"code\":\"A1\",\"status\":\"SOLD\"}]}", MediaType.APPLICATION_JSON));

        Showtime showtime = connector.showtime(partner, ShowtimeId.of("2"));

        assertEquals(Money.of("28.50"), showtime.getPrice());
        assertEquals(new Seat(SeatCode.of("A1"), SeatStatus.SOLD, SeatKind.STANDARD), showtime.getSeats().get(0));
    }

    @Test
    public void showtimeMediaIsPassedOnSanitized() {
        server.expect(requestTo(URL + "/showtimes")).andRespond(withSuccess(
                "[{\"id\":3,\"movieTitle\":\"Filme\",\"room\":\"Sala 1\",\"startsAt\":\"2026-12-03T21:30:00\","
                        + "\"price\":30,\"posterUrl\":\"http://localhost:4300/media/posters/filme.png\","
                        + "\"bannerUrl\":\"file:///etc/passwd\"}]", MediaType.APPLICATION_JSON));

        Showtime showtime = connector.showtimes(partner).get(0);

        assertEquals("http://localhost:4300/media/posters/filme.png", showtime.getPosterUrl());
        assertEquals(null, showtime.getBannerUrl());
    }

    @Test
    public void movieSheetIsPassedOnSanitizedFieldByFieldBySpec036() {
        server.expect(requestTo(URL + "/showtimes")).andRespond(withSuccess(
                "[{\"id\":3,\"movieTitle\":\"Filme\",\"room\":\"Sala 1\",\"startsAt\":\"2026-12-03T21:30:00\","
                        + "\"price\":30,\"movie\":{\"synopsis\":\" Uma IA. \",\"ageRating\":\"15\","
                        + "\"genres\":[\"Drama\",\"\",\"Suspense\"],\"releaseYear\":1500,"
                        + "\"trailerUrl\":\"javascript:alert(1)\",\"unknownField\":true}},"
                        + "{\"id\":4,\"movieTitle\":\"Outro\",\"room\":\"Sala 2\",\"startsAt\":\"2026-12-03T22:00:00\","
                        + "\"price\":30,\"movie\":{\"ageRating\":\"99\"}}]", MediaType.APPLICATION_JSON));

        List<Showtime> showtimes = connector.showtimes(partner);
        MovieDetails movie = showtimes.get(0).getMovie();

        assertEquals("Uma IA.", movie.getSynopsis());
        assertNull(movie.getAgeRating());
        assertEquals(Arrays.asList("Drama", "Suspense"), movie.getGenres());
        assertNull(movie.getReleaseYear());
        assertNull(movie.getTrailerUrl());
        /*nothing valid: no sheet*/
        assertNull(showtimes.get(1).getMovie());
    }

    @Test
    public void ticketTypesAndSeatKindsAreTranslated() {
        server.expect(requestTo(URL + "/showtimes/1")).andRespond(withSuccess(
                "{\"id\":1,\"movieTitle\":\"Filme\",\"room\":\"Sala 1\",\"startsAt\":\"2026-12-03T19:00:00\","
                        + "\"endsAt\":\"2026-12-03T21:00:00\","
                        + "\"price\":32,\"status\":\"SCHEDULED\",\"ticketTypes\":["
                        + "{\"code\":\"INTEIRA\",\"label\":\"Inteira\",\"price\":32},"
                        + "{\"code\":\"MEIA_ESTUDANTE\",\"label\":\"Meia-entrada estudante\",\"price\":16}],"
                        + "\"seats\":[{\"code\":\"E1\",\"status\":\"AVAILABLE\",\"kind\":\"WHEELCHAIR\"}]}",
                MediaType.APPLICATION_JSON));

        Showtime showtime = connector.showtime(partner, ShowtimeId.of("1"));

        assertEquals(2, showtime.getTicketTypes().size());
        assertEquals(new TicketType(TicketTypeCode.of("MEIA_ESTUDANTE"), "Meia-entrada estudante", Money.of("16")),
                showtime.getTicketTypes().get(1));
        assertEquals(SeatKind.WHEELCHAIR, showtime.getSeats().get(0).getKind());
        /*spec 033: the end of the showtime*/
        assertEquals(java.time.LocalDateTime.of(2026, 12, 3, 21, 0), showtime.getEndsAt());
    }

    @Test
    public void showtimeWithoutEndOrEndingBeforeTheStart() {
        server.expect(requestTo(URL + "/showtimes/1")).andRespond(withSuccess(
                "{\"id\":1,\"movieTitle\":\"F\",\"room\":\"S\",\"startsAt\":\"2026-12-03T19:00:00\",\"price\":32}",
                MediaType.APPLICATION_JSON));
        org.junit.Assert.assertNull(connector.showtime(partner, ShowtimeId.of("1")).getEndsAt());
        server.verify();
        server.reset();
        server.expect(requestTo(URL + "/showtimes/1")).andRespond(withSuccess(
                "{\"id\":1,\"movieTitle\":\"F\",\"room\":\"S\",\"startsAt\":\"2026-12-03T19:00:00\","
                        + "\"endsAt\":\"2026-12-03T18:00:00\",\"price\":32}",
                MediaType.APPLICATION_JSON));
        assertCode(8007, () -> connector.showtime(partner, ShowtimeId.of("1")));
    }

    @Test
    public void invalidTicketTypeIsAPartnerFailure() {
        server.expect(requestTo(URL + "/showtimes/1")).andRespond(withSuccess(
                "{\"id\":1,\"movieTitle\":\"F\",\"room\":\"S\",\"startsAt\":\"2026-12-03T19:00:00\",\"price\":32,"
                        + "\"ticketTypes\":[{\"code\":\"meia\",\"label\":\"x\",\"price\":16}]}", MediaType.APPLICATION_JSON));
        assertError(8007, () -> connector.showtime(partner, ShowtimeId.of("1")));
    }

    @Test
    public void reserveWithoutKeySendsNoIdempotencyHeader() {
        server.expect(requestTo(URL + "/reservations"))
                .andExpect(request -> assertEquals(null, request.getHeaders().getFirst("Idempotency-Key")))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"code\":\"abc-2\",\"showtimeId\":1,\"seats\":[\"F7\"],\"status\":\"EXPIRED\"}"));
        assertEquals(ReservationStatus.EXPIRED, connector.reserve(partner, ShowtimeId.of("1"), seats("F7"), null).getStatus());
        server.verify();
    }

    @Test
    public void partnerErrorsAreTranslated() {
        expectReserveError(HttpStatus.CONFLICT, 8003);
        expectReserveError(HttpStatus.NOT_FOUND, 8002);
        expectReserveError(HttpStatus.UNPROCESSABLE_ENTITY, 8006);
        expectReserveError(HttpStatus.UNAUTHORIZED, 8007);
        expectReserveError(HttpStatus.INTERNAL_SERVER_ERROR, 8007);
    }

    @Test
    public void releaseOfUnknownReservationIsNotFound() {
        server.expect(requestTo(URL + "/reservations/abc/release")).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertError(8004, () -> connector.release(partner, ReservationCode.of("abc")));
    }

    @Test
    public void nonNumericShowtimeIsNotFoundWithoutCallingThePartner() {
        assertError(8002, () -> connector.showtime(partner, ShowtimeId.of("abc")));
        server.verify();
    }

    @Test
    public void unexpectedPartnerResponseIsAPartnerFailure() {
        server.expect(requestTo(URL + "/reservations")).andRespond(withStatus(HttpStatus.CREATED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":\"abc\",\"showtimeId\":1,\"seats\":[\"F7\"],\"status\":\"WHATEVER\"}"));
        assertError(8007, () -> connector.reserve(partner, ShowtimeId.of("1"), seats("F7"), null));
    }

    private void expectReserveError(HttpStatus status, int errorCode) {
        server.reset();
        server.expect(requestTo(URL + "/reservations")).andRespond(withStatus(status));
        assertError(errorCode, () -> connector.reserve(partner, ShowtimeId.of("1"), seats("F7"), null));
    }

    private static void assertError(int errorCode, Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }

    /*spec 026, R2: only reservation code, amount, method and deadline go to the partner*/
    @Test
    public void chargeSendsOnlyAmountMethodAndDeadlineAndTranslatesTheCharge() {
        server.expect(requestTo(URL + "/reservations/abc-1/charge"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Api-Key", "secret"))
                .andExpect(content().json("{\"amount\":50.00,\"method\":\"PIX\",\"expiresAt\":\"2026-12-06T12:10:00\"}", true))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"chargeId\":\"c-1\",\"reservationCode\":\"abc-1\",\"method\":\"PIX\",\"amount\":50.0,"
                                + "\"status\":\"PENDING\",\"pixQrCode\":\"PIX-PARTNER-SIM|c-1|50.00\","
                                + "\"expiresAt\":\"2026-12-06T12:10:00\"}"));

        Charge charge = connector.requestCharge(partner, ReservationCode.of("abc-1"),
                new ChargeRequest(Money.of("50"), ChargeMethod.PIX, java.time.LocalDateTime.of(2026, 12, 6, 12, 10)));

        assertEquals("c-1", charge.getChargeId());
        assertEquals(ChargeStatus.PENDING, charge.getStatus());
        assertEquals(Money.of("50"), charge.getAmount());
        assertEquals("PIX-PARTNER-SIM|c-1|50.00", charge.getPixQrCode());
        server.verify();
    }

    /*spec 043: the debit card is paid in the checkout of the partner, like the credit card*/
    @Test
    public void debitCardChargeCarriesTheCheckoutUrl() {
        server.expect(requestTo(URL + "/reservations/abc-1/charge"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.method").value("DEBIT_CARD"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"chargeId\":\"c-1\",\"reservationCode\":\"abc-1\",\"method\":\"DEBIT_CARD\",\"amount\":50.0,"
                                + "\"status\":\"PENDING\",\"checkoutUrl\":\"http://localhost:4300/checkout/c-1\","
                                + "\"expiresAt\":\"2026-12-06T12:10:00\"}"));

        Charge charge = connector.requestCharge(partner, ReservationCode.of("abc-1"),
                new ChargeRequest(Money.of("50"), ChargeMethod.DEBIT_CARD, null));

        assertEquals(ChargeMethod.DEBIT_CARD, charge.getMethod());
        assertEquals("http://localhost:4300/checkout/c-1", charge.getCheckoutUrl());
        server.verify();
    }

    /*spec 018, R4: a refunded charge tells when the partner canceled its invoice*/
    @Test
    public void refundedChargeCarriesTheCanceledInvoice() {
        server.expect(requestTo(URL + "/reservations/abc-1/charge"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"chargeId\":\"c-1\",\"reservationCode\":\"abc-1\",\"method\":\"PIX\",\"amount\":50.0,"
                                + "\"status\":\"REFUNDED\",\"invoiceNumber\":\"NFP-1\","
                                + "\"refundedAt\":\"2026-12-06T12:20:00\",\"invoiceCanceledAt\":\"2026-12-06T12:20:00\"}"));

        Charge charge = connector.charge(partner, ReservationCode.of("abc-1"));

        assertEquals(ChargeStatus.REFUNDED, charge.getStatus());
        assertEquals("NFP-1", charge.getInvoiceNumber());
        assertEquals(java.time.LocalDateTime.of(2026, 12, 6, 12, 20), charge.getInvoiceCanceledAt());
        server.verify();
    }

    @Test
    public void chargeErrorsAreTranslated() {
        server.expect(requestTo(URL + "/reservations/abc-1/charge")).andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        server.expect(requestTo(URL + "/reservations/abc-1/charge")).andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo(URL + "/reservations/abc-1/charge/refund")).andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT));
        server.expect(requestTo(URL + "/reservations/abc-1/charge")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"chargeId\":\"c-1\",\"status\":\"WHATEVER\"}", MediaType.APPLICATION_JSON));
        ReservationCode code = ReservationCode.of("abc-1");

        assertCode(8015, () -> connector.requestCharge(partner, code,
                new ChargeRequest(Money.of("50"), ChargeMethod.CREDIT_CARD, null)));
        assertCode(8014, () -> connector.charge(partner, code));
        assertCode(8016, () -> connector.refundCharge(partner, code));
        assertCode(8007, () -> connector.charge(partner, code));
    }

    private static void assertCode(int code, Runnable call) {
        try {
            call.run();
            fail();
        } catch (ApiException e) {
            assertEquals(code, e.getErrorCode());
        }
    }
}
