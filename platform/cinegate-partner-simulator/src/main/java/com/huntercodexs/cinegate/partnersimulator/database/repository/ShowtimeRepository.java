package com.huntercodexs.cinegate.partnersimulator.database.repository;

import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShowtimeRepository extends JpaRepository<ShowtimeEntity, Long> {

    List<ShowtimeEntity> findAllByOrderByStartsAtAsc();

    /*spec 036: the showtimes of one cinema (tenant)*/
    List<ShowtimeEntity> findByTenantOrderByStartsAtAsc(String tenant);

    long countByTenant(String tenant);
}
