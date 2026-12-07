package com.huntercodexs.cinegate.partnersimulator.database.repository;

import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.domain.ChargeStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ChargeRepository extends JpaRepository<ChargeEntity, Long> {

    Optional<ChargeEntity> findByChargeId(String chargeId);

    Optional<ChargeEntity> findByReservation(ReservationEntity reservation);

    /*back-office (spec 034)*/
    List<ChargeEntity> findByReservationIn(Collection<ReservationEntity> reservations);

    List<ChargeEntity> findByStatus(ChargeStatus status, Pageable pageable);

    /*back-office of one cinema (spec 036)*/
    List<ChargeEntity> findByReservation_Showtime_Tenant(String tenant, Pageable pageable);

    List<ChargeEntity> findByStatusAndReservation_Showtime_Tenant(ChargeStatus status, String tenant, Pageable pageable);
}
