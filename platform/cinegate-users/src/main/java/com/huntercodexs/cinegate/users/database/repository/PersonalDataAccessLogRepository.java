package com.huntercodexs.cinegate.users.database.repository;

import com.huntercodexs.cinegate.users.database.model.PersonalDataAccessLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PersonalDataAccessLogRepository extends JpaRepository<PersonalDataAccessLogEntity, Long> {
}
