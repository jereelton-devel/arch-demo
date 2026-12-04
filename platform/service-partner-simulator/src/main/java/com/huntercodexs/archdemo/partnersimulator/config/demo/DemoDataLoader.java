package com.huntercodexs.archdemo.partnersimulator.config.demo;

import com.huntercodexs.archdemo.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.archdemo.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.archdemo.partnersimulator.domain.Money;
import com.huntercodexs.archdemo.partnersimulator.domain.RoomLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;

/**
 * Demo catalog: created on startup when the simulator database has no showtimes. Showtimes created before
 * spec 003 receive the default ticket types.
 */
@Slf4j
@Component
public class DemoDataLoader implements ApplicationRunner {

    private static final RoomLayout DEMO_ROOM = RoomLayout.of(5, 8);

    @Autowired
    ShowtimeRepository repository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            long updated = repository.findAll().stream().filter(ShowtimeEntity::ensureTicketTypes).count();
            if (updated > 0) {
                log.info("Default ticket types added to " + updated + " showtime(s)");
            }
            return;
        }
        LocalDate tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        repository.save(ShowtimeEntity.create("O Ultimo Algoritmo", "Sala 1",
                tomorrow.atTime(LocalTime.of(19, 0)), Money.of("32.00"), DEMO_ROOM));
        repository.save(ShowtimeEntity.create("Microsservicos em Marte", "Sala 2",
                tomorrow.atTime(LocalTime.of(21, 30)), Money.of("28.50"), DEMO_ROOM));
        log.info("Demo showtimes created");
    }
}
