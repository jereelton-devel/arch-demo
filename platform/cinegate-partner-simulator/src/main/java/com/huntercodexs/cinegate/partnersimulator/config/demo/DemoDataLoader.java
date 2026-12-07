package com.huntercodexs.cinegate.partnersimulator.config.demo;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenant;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenants;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.huntercodexs.cinegate.partnersimulator.domain.MediaUrl;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Demo catalog, created on startup for each cinema (tenant, spec 036) that has no showtimes. Showtimes created before
 * spec 003 receive the default ticket types; demo movies without media receive the demo poster and banner (served by
 * the Cine Demo site, partner.demo.media-base-url).
 */
@Slf4j
@Component
public class DemoDataLoader implements ApplicationRunner {

    private static final RoomLayout DEMO_ROOM = RoomLayout.of(5, 8);

    /*fictional movies of the demonstration; media file name = slug of the title; banner extension per movie*/
    static final List<DemoMovie> MOVIES = Arrays.asList(
            new DemoMovie("O Ultimo Algoritmo", "Sala 1", 0, 19, 0, "32.00", "gif"),
            new DemoMovie("Microsservicos em Marte", "Sala 2", 0, 21, 30, "28.50", "webm"),
            new DemoMovie("Cache Invalido", "Sala 1", 1, 18, 0, "26.00", "png"),
            new DemoMovie("A Ultima Sessao do Servidor", "Sala 2", 1, 20, 30, "30.00", "png"));

    @Autowired
    ShowtimeRepository repository;

    @Autowired
    Tenants tenants;

    @Value("${partner.demo.media-base-url:http://localhost:4300/media}")
    String mediaBaseUrl;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        long updated = repository.findAll().stream().filter(ShowtimeEntity::ensureTicketTypes).count();
        if (updated > 0) {
            log.info("Default ticket types added to " + updated + " showtime(s)");
        }
        long withMedia = repository.findAll().stream().filter(this::ensureDemoMedia).count();
        if (withMedia > 0) {
            log.info("Demo media added to " + withMedia + " showtime(s)");
        }
        int index = 0;
        for (Tenant tenant : tenants.all()) {
            if (repository.countByTenant(tenant.getCode()) == 0) {
                createCatalog(tenant, index);
            }
            index++;
        }
    }

    private void createCatalog(Tenant tenant, int index) {
        LocalDate tomorrow = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        for (DemoMovie movie : MOVIES) {
            /*each cinema shows the movies of its turn first, then the others an hour later*/
            boolean own = movie.cinema == index % 2;
            LocalTime time = LocalTime.of(movie.hour, movie.minute).plusHours(own ? 0 : 1);
            ShowtimeEntity showtime = ShowtimeEntity.create(movie.title, movie.room, tomorrow.atTime(time),
                    Money.of(movie.price), DEMO_ROOM).belongsTo(tenant.getCode());
            ensureDemoMedia(showtime);
            repository.save(showtime);
        }
        log.info("Demo showtimes created for " + tenant.getCode());
    }

    /** Poster and banner of a demo movie that has none yet. */
    boolean ensureDemoMedia(ShowtimeEntity showtime) {
        if (showtime.getPosterUrl() != null || showtime.getBannerUrl() != null) {
            return false;
        }
        for (DemoMovie movie : MOVIES) {
            if (movie.title.equals(showtime.getMovieTitle())) {
                String slug = slug(movie.title);
                showtime.media(MediaUrl.ofNullable(mediaBaseUrl + "/posters/" + slug + ".png"),
                        MediaUrl.ofNullable(mediaBaseUrl + "/banners/" + slug + "." + movie.bannerExtension));
                return true;
            }
        }
        return false;
    }

    static String slug(String title) {
        String plain = Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    static final class DemoMovie {
        final String title;
        final String room;
        final int cinema;
        final int hour;
        final int minute;
        final String price;
        final String bannerExtension;

        DemoMovie(String title, String room, int cinema, int hour, int minute, String price, String bannerExtension) {
            this.title = title;
            this.room = room;
            this.cinema = cinema;
            this.hour = hour;
            this.minute = minute;
            this.price = price;
            this.bannerExtension = bannerExtension;
        }
    }
}
