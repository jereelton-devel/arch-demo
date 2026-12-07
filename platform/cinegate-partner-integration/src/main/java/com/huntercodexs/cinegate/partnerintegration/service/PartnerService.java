package com.huntercodexs.cinegate.partnerintegration.service;

import com.huntercodexs.cinegate.partnerintegration.domain.ChargeMethod;
import com.huntercodexs.cinegate.partnerintegration.domain.ChargeRequest;
import com.huntercodexs.cinegate.partnerintegration.domain.Money;
import com.huntercodexs.cinegate.partnerintegration.dto.ChargeDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ChargeRequestDto;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiError;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.connector.PartnerConnector;
import com.huntercodexs.cinegate.partnerintegration.connector.PartnerConnectors;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.IdempotencyKey;
import com.huntercodexs.cinegate.partnerintegration.domain.PartnerScope;
import com.huntercodexs.cinegate.partnerintegration.domain.ReservationCode;
import com.huntercodexs.cinegate.partnerintegration.domain.SeatSelection;
import com.huntercodexs.cinegate.partnerintegration.domain.ShowtimeId;
import com.huntercodexs.cinegate.partnerintegration.dto.PartnerDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ReservationRequestDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ShowtimeDetailDto;
import com.huntercodexs.cinegate.partnerintegration.dto.ShowtimeDto;
import com.huntercodexs.cinegate.partnerintegration.mapper.IntegrationMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Entry point of the sales services to the partners: finds the partner and delegates to its connector.
 * Every operation receives the caller {@link PartnerScope}: a partner only reads its own data.
 */
@Service
public class PartnerService {

    @Autowired
    PartnerRepository repository;

    @Autowired
    PartnerConnectors connectors;

    public List<PartnerDto> partners(PartnerScope scope) {
        return partners(scope, null, null);
    }

    /** Spec 036: optionally only the cinemas of a city and/or state (UF); partners without address are left out. */
    public List<PartnerDto> partners(PartnerScope scope, String city, String state) {
        String cityFilter = city == null || city.trim().isEmpty() ? null : city;
        String stateFilter = state == null || state.trim().isEmpty() ? null : state;
        if (stateFilter != null && !stateFilter.trim().matches("[A-Za-z]{2}")) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [state]");
        }
        boolean filtered = cityFilter != null || stateFilter != null;
        return repository.findAllByOrderByIdAsc().stream()
                .filter(partner -> scope.allows(partner.getCode()))
                .filter(partner -> !filtered
                        || (partner.getAddress() != null && partner.getAddress().isIn(cityFilter, stateFilter)))
                .map(IntegrationMapper::toPartner)
                .collect(Collectors.toList());
    }

    /*the partner identified by the credential (partner scope only)*/
    public PartnerDto me(PartnerScope scope) {
        if (!scope.isPartner()) {
            throw new ApiException(ApiError.PARTNER_FORBIDDEN);
        }
        return repository.findByCode(scope.partnerCode())
                .map(IntegrationMapper::toPartner)
                .orElseThrow(() -> new ApiException(ApiError.PARTNER_FORBIDDEN));
    }

    public List<ShowtimeDto> showtimes(PartnerScope scope, String partnerId) {
        PartnerEntity partner = find(scope, partnerId);
        return connector(partner).showtimes(partner).stream()
                .map(IntegrationMapper::toShowtime)
                .collect(Collectors.toList());
    }

    public ShowtimeDetailDto showtime(PartnerScope scope, String partnerId, String showtimeId) {
        PartnerEntity partner = find(scope, partnerId);
        return IntegrationMapper.toShowtimeDetail(connector(partner).showtime(partner, ShowtimeId.of(showtimeId)));
    }

    /** key: Idempotency-Key of the caller (may be null), passed on to the partner system. */
    public ReservationDto reserve(PartnerScope scope, String partnerId, ReservationRequestDto request,
                                  IdempotencyKey key) {
        ensureCanReserve(scope);
        SeatSelection seats = SeatSelection.of(request.getSeats());
        ShowtimeId showtimeId = ShowtimeId.of(request.getShowtimeId());
        PartnerEntity partner = find(scope, partnerId);
        return IntegrationMapper.toReservation(connector(partner).reserve(partner, showtimeId, seats, key));
    }

    public ReservationDto confirm(PartnerScope scope, String partnerId, String code) {
        ensureCanReserve(scope);
        PartnerEntity partner = find(scope, partnerId);
        return IntegrationMapper.toReservation(connector(partner).confirm(partner, ReservationCode.of(code)));
    }

    public ReservationDto release(PartnerScope scope, String partnerId, String code) {
        ensureCanReserve(scope);
        PartnerEntity partner = find(scope, partnerId);
        return IntegrationMapper.toReservation(connector(partner).release(partner, ReservationCode.of(code)));
    }

    /** Spec 026: the platform asks the partner to charge the reservation (one charge per reservation). */
    public ChargeDto requestCharge(PartnerScope scope, String partnerId, String code, ChargeRequestDto request) {
        ensureCanReserve(scope);
        PartnerEntity partner = find(scope, partnerId);
        ChargeRequest charge = new ChargeRequest(Money.of(request.getAmount()),
                ChargeMethod.valueOf(request.getMethod()), request.getExpiresAt());
        return IntegrationMapper.toCharge(connector(partner).requestCharge(partner, ReservationCode.of(code), charge));
    }

    public ChargeDto charge(PartnerScope scope, String partnerId, String code) {
        ensureCanReserve(scope);
        PartnerEntity partner = find(scope, partnerId);
        return IntegrationMapper.toCharge(connector(partner).charge(partner, ReservationCode.of(code)));
    }

    public ChargeDto refundCharge(PartnerScope scope, String partnerId, String code) {
        ensureCanReserve(scope);
        PartnerEntity partner = find(scope, partnerId);
        return IntegrationMapper.toCharge(connector(partner).refundCharge(partner, ReservationCode.of(code)));
    }

    /*a partner gets 403 for any other partner id, existing or not (no enumeration)*/
    private PartnerEntity find(PartnerScope scope, String partnerId) {
        PartnerEntity partner = repository.findByPublicId(partnerId).orElse(null);
        if (partner == null || !scope.allows(partner.getCode())) {
            throw new ApiException(scope.isPartner() ? ApiError.PARTNER_FORBIDDEN : ApiError.PARTNER_NOT_FOUND);
        }
        return partner;
    }

    private static void ensureCanReserve(PartnerScope scope) {
        if (!scope.canReserve()) {
            throw new ApiException(ApiError.PARTNER_FORBIDDEN);
        }
    }

    private PartnerConnector connector(PartnerEntity partner) {
        return connectors.of(partner);
    }
}
