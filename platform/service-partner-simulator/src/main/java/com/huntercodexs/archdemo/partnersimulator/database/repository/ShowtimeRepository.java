package com.huntercodexs.archdemo.partnersimulator.database.repository;

import com.huntercodexs.archdemo.partnersimulator.database.model.ShowtimeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShowtimeRepository extends JpaRepository<ShowtimeEntity, Long> {

    List<ShowtimeEntity> findAllByOrderByStartsAtAsc();
}
