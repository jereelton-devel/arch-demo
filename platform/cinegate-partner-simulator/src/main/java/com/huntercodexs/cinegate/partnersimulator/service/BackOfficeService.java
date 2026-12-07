package com.huntercodexs.cinegate.partnersimulator.service;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.TenantContext;
import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ChargeRepository;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ReservationRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import com.huntercodexs.cinegate.partnersimulator.dto.backoffice.BackOfficeChargeDto;
import com.huntercodexs.cinegate.partnersimulator.dto.backoffice.BackOfficeReservationDto;
import com.huntercodexs.cinegate.partnersimulator.mapper.SimulatorMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reads of the partner back-office (spec 034): recent reservations and charges, newest first. */
@Service
@Transactional(readOnly = true)
public class BackOfficeService {

    public static final int DEFAULT_LIMIT = 50;
    public static final int MAX_LIMIT = 200;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    ChargeRepository chargeRepository;

    @Autowired
    ChargeService charges;

    public List<BackOfficeReservationDto> reservations(Long showtimeId, Integer limit) {
        Pageable page = newestFirst(limit);
        String tenant = TenantContext.code();
        List<ReservationEntity> reservations = showtimeId != null
                ? reservationRepository.findByShowtime_Id(showtimeId, page).stream()
                .filter(reservation -> TenantContext.allows(reservation.getShowtime().getTenant()))
                .collect(Collectors.toList())
                : tenant == null ? reservationRepository.findAll(page).getContent()
                : reservationRepository.findByShowtime_Tenant(tenant, page);
        Map<Long, ChargeEntity> chargeByReservation = reservations.isEmpty() ? Collections.emptyMap()
                : chargeRepository.findByReservationIn(reservations).stream()
                .collect(Collectors.toMap(charge -> charge.getReservation().getId(), Function.identity()));
        return reservations.stream()
                .map(reservation -> SimulatorMapper.toBackOfficeReservation(reservation,
                        chargeByReservation.get(reservation.getId()), charges.checkoutBaseUrl()))
                .collect(Collectors.toList());
    }

    public List<BackOfficeChargeDto> charges(ChargeStatus status, Integer limit) {
        Pageable page = newestFirst(limit);
        String tenant = TenantContext.code();
        List<ChargeEntity> found;
        if (tenant == null) {
            found = status == null ? chargeRepository.findAll(page).getContent()
                    : chargeRepository.findByStatus(status, page);
        } else {
            found = status == null ? chargeRepository.findByReservation_Showtime_Tenant(tenant, page)
                    : chargeRepository.findByStatusAndReservation_Showtime_Tenant(status, tenant, page);
        }
        return found.stream()
                .map(charge -> SimulatorMapper.toBackOfficeCharge(charge, charges.checkoutBaseUrl()))
                .collect(Collectors.toList());
    }

    static Pageable newestFirst(Integer limit) {
        int size = limit == null || limit < 1 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        return PageRequest.of(0, size, Sort.by(Sort.Direction.DESC, "id"));
    }
}
