package com.huntercodexs.archdemo.partnersimulator.database.repository;

import com.huntercodexs.archdemo.partnersimulator.database.model.ReservationEntity;
import com.huntercodexs.archdemo.partnersimulator.domain.ReservationCode;
import com.huntercodexs.archdemo.partnersimulator.domain.ReservationStatus;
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
}
