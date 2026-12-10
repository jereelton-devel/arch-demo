package com.huntercodexs.banksimulator.database.repository;

import com.huntercodexs.banksimulator.database.model.SessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SessionRepository extends JpaRepository<SessionEntity, Long> {

    Optional<SessionEntity> findByTokenHash(String tokenHash);
}
