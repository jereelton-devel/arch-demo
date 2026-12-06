package com.huntercodexs.cinegate.partnerintegration.service;

import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.connector.PartnerConnector;
import com.huntercodexs.cinegate.partnerintegration.connector.PartnerConnectors;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.*;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationRequestDto;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class PartnerServiceTest {

    private PartnerService service;
    private PartnerConnector connector;
    private PartnerRepository repository;
    private final PartnerEntity partner = PartnerEntity.register("CINE-DEMO", "Cine Demo",
            BaseUrl.of("http://localhost:33010"), ConnectorType.SIMULATOR);

    @Before
    public void setUp() {
        repository = mock(PartnerRepository.class);
        when(repository.findByPublicId("00000000-0000-4000-8000-000000000001")).thenReturn(Optional.of(partner));
        when(repository.findByPublicId("00000000-0000-4000-8000-000000000002")).thenReturn(Optional.empty());
        connector = mock(PartnerConnector.class);
        when(connector.type()).thenReturn(ConnectorType.SIMULATOR);
        service = new PartnerService();
        service.repository = repository;
        service.connectors = new PartnerConnectors(Collections.singletonList(connector));
    }

    private static ReservationRequestDto request(String... seats) {
        ReservationRequestDto request = new ReservationRequestDto();
        request.setShowtimeId("1");
        request.setSeats(Arrays.asList(seats));
        return request;
    }

    @Test
    public void reserveDelegatesToThePartnerConnector() {
        SeatSelection seats = SeatSelection.of(Arrays.asList("F7", "F8"));
        when(connector.reserve(partner, ShowtimeId.of("1"), seats, IdempotencyKey.of("k-1"))).thenReturn(
                new Reservation(ReservationCode.of("abc"), ShowtimeId.of("1"), seats, ReservationStatus.RESERVED, null));

        ReservationDto reservation = service.reserve(PartnerScope.platform(), "00000000-0000-4000-8000-000000000001", request("f7", "F8"), IdempotencyKey.of("k-1"));

        assertEquals("abc", reservation.getCode());
        assertEquals(Arrays.asList("F7", "F8"), reservation.getSeats());
        assertEquals("RESERVED", reservation.getStatus());
    }

    @Test
    public void unknownPartner() {
        try {
            service.reserve(PartnerScope.platform(), "00000000-0000-4000-8000-000000000002", request("F7"), null);
            fail();
        } catch (ApiException e) {
            assertEquals(8001, e.getErrorCode());
        }
        verify(connector, never()).reserve(any(), any(), any(), any());
    }

    @Test(expected = IllegalArgumentException.class)
    public void repeatedSeatsAreRejectedBeforeCallingThePartner() {
        service.reserve(PartnerScope.platform(), "00000000-0000-4000-8000-000000000001", request("F7", "F7"), null);
    }

    private static final PartnerScope CINE_DEMO = PartnerScope.fromHeader("CINE-DEMO");
    private static final PartnerScope OTHER = PartnerScope.fromHeader("CINE-OTHER");

    @Test
    public void partnerScopeSeesOnlyItsOwnData() {
        when(repository.findAllByOrderByIdAsc()).thenReturn(Collections.singletonList(partner));
        when(repository.findByCode("CINE-DEMO")).thenReturn(Optional.of(partner));

        assertEquals(1, service.partners(CINE_DEMO).size());
        assertEquals(0, service.partners(OTHER).size());
        assertEquals(1, service.partners(PartnerScope.platform()).size());
        assertEquals("CINE-DEMO", service.me(CINE_DEMO).getCode());
        service.showtimes(CINE_DEMO, "00000000-0000-4000-8000-000000000001");
        verify(connector).showtimes(partner);
    }

    @Test
    public void partnerScopeGets403ForOtherPartnersAndReservations() {
        expectForbidden(() -> service.showtimes(OTHER, "00000000-0000-4000-8000-000000000001"));
        expectForbidden(() -> service.showtimes(CINE_DEMO, "00000000-0000-4000-8000-000000000002"));
        expectForbidden(() -> service.reserve(CINE_DEMO, "00000000-0000-4000-8000-000000000001", request("F7"), null));
        expectForbidden(() -> service.release(CINE_DEMO, "00000000-0000-4000-8000-000000000001", "abc"));
        expectForbidden(() -> service.me(PartnerScope.platform()));
        verify(connector, never()).reserve(any(), any(), any(), any());
    }

    @Test
    public void platformGets404ForUnknownPartner() {
        try {
            service.showtimes(PartnerScope.platform(), "00000000-0000-4000-8000-000000000002");
            fail();
        } catch (ApiException e) {
            assertEquals(8001, e.getErrorCode());
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidScopeHeaderIsRejected() {
        PartnerScope.fromHeader("cine demo");
    }

    private static void expectForbidden(Runnable action) {
        try {
            action.run();
            fail();
        } catch (ApiException e) {
            assertEquals(8008, e.getErrorCode());
        }
    }
}
