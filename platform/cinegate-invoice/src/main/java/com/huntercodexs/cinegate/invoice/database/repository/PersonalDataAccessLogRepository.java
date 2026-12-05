package com.huntercodexs.cinegate.invoice.database.repository;

import com.huntercodexs.cinegate.invoice.database.model.PersonalDataAccessLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PersonalDataAccessLogRepository extends JpaRepository<PersonalDataAccessLogEntity, Long> {
}
