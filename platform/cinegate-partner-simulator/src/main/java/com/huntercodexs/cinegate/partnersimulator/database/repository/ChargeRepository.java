package com.huntercodexs.cinegate.partnersimulator.database.repository;

import com.huntercodexs.cinegate.partnersimulator.database.model.ChargeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ChargeRepository extends JpaRepository<ChargeEntity, Long> {

    Optional<ChargeEntity> findByChargeId(String chargeId);

    Optional<ChargeEntity> findByReservation(ReservationEntity reservation);
}
