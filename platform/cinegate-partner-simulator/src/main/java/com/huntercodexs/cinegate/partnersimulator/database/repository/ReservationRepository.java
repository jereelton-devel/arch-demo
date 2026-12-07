package com.huntercodexs.cinegate.partnersimulator.database.repository;

import com.huntercodexs.cinegate.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationCode;
import com.huntercodexs.cinegate.partnersimulator.domain.ReservationStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<ReservationEntity, Long> {

    Optional<ReservationEntity> findByCode(ReservationCode code);

    Optional<ReservationEntity> findByIdempotencyKey(String idempotencyKey);

    List<ReservationEntity> findByShowtime_IdAndStatus(Long showtimeId, ReservationStatus status);

    List<ReservationEntity> findByStatusAndExpiresAtLessThanEqual(ReservationStatus status, LocalDateTime now);

    /*back-office (spec 034)*/
    List<ReservationEntity> findByShowtime_Id(Long showtimeId, Pageable pageable);

    /*back-office of one cinema (spec 036)*/
    List<ReservationEntity> findByShowtime_Tenant(String tenant, Pageable pageable);
}
