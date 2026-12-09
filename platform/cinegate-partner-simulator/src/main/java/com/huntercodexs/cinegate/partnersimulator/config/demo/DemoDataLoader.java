package com.huntercodexs.cinegate.partnersimulator.config.demo;

import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenant;
import com.huntercodexs.cinegate.partnersimulator.config.tenant.Tenants;
import com.huntercodexs.cinegate.partnersimulator.database.model.ShowtimeEntity;
import com.huntercodexs.cinegate.partnersimulator.domain.ShowtimeStatus;
import com.huntercodexs.cinegate.partnersimulator.database.repository.ShowtimeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.cinegate.partnersimulator.domain.MediaUrl;
import com.huntercodexs.cinegate.partnersimulator.dto.MovieDetailsDto;
import com.huntercodexs.cinegate.partnersimulator.mapper.SimulatorMapper;
import com.huntercodexs.cinegate.partnersimulator.domain.Money;
import com.huntercodexs.cinegate.partnersimulator.domain.RoomLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Demo catalog of each cinema (tenant, spec 036): on startup and by the {@link DemoCatalogJob}, a cinema without an
 * upcoming showtime of the demo movies (scheduled and starting more than partner.demo.catalog-lead-minutes from now)
 * receives a new day of them, tomorrow, so the storefront always has movies with a banner on sale. Showtimes created before
 * spec 003 receive the default ticket types; demo movies without media receive the demo poster and banner (served by
 * the Cine Demo site, partner.demo.media-base-url) and the movie sheet of demo/movies.json (spec 036, R14).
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

    @Autowired
    Clock clock;

    @Value("${partner.demo.media-base-url:http://localhost:4300/media}")
    String mediaBaseUrl;

    /*a demo showtime starting sooner than this no longer counts: the next day is created before the last one ends*/
    @Value("${partner.demo.catalog-lead-minutes:120}")
    long catalogLeadMinutes;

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
        Map<String, MovieDetailsDto> sheets = movieSheets();
        long withSheet = repository.findAll().stream().filter(showtime -> ensureDemoMovie(showtime, sheets)).count();
        if (withSheet > 0) {
            log.info("Demo movie sheet added to " + withSheet + " showtime(s)");
        }
        ensureUpcomingCatalog(sheets);
    }

    /** Creates a new day of demo showtimes for each cinema without an upcoming one; returns the cinemas served. */
    @Transactional
    public int ensureUpcomingCatalog() {
        return ensureUpcomingCatalog(movieSheets());
    }

    private int ensureUpcomingCatalog(Map<String, MovieDetailsDto> sheets) {
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
        List<String> titles = MOVIES.stream().map(movie -> movie.title).collect(Collectors.toList());
        int created = 0;
        int index = 0;
        for (Tenant tenant : tenants.all()) {
            boolean upcoming = repository.findByTenantAndMovieTitleInAndStartsAtAfter(tenant.getCode(), titles,
                    now.plusMinutes(catalogLeadMinutes)).stream()
                    .anyMatch(showtime -> showtime.getStatus() == ShowtimeStatus.SCHEDULED);
            if (!upcoming) {
                createCatalog(tenant, index, sheets, now.toLocalDate().plusDays(1));
                created++;
            }
            index++;
        }
        return created;
    }

    private void createCatalog(Tenant tenant, int index, Map<String, MovieDetailsDto> sheets, LocalDate tomorrow) {
        for (DemoMovie movie : MOVIES) {
            /*each cinema shows the movies of its turn first, then the others an hour later*/
            boolean own = movie.cinema == index % 2;
            LocalTime time = LocalTime.of(movie.hour, movie.minute).plusHours(own ? 0 : 1);
            ShowtimeEntity showtime = ShowtimeEntity.create(movie.title, movie.room, tomorrow.atTime(time),
                    Money.of(movie.price), DEMO_ROOM).belongsTo(tenant.getCode());
            ensureDemoMedia(showtime);
            ensureDemoMovie(showtime, sheets);
            repository.save(showtime);
        }
        log.info("Demo showtimes created for " + tenant.getCode() + " on " + tomorrow);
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

    /** Movie sheet of a demo movie that has none yet (spec 036, R14). */
    boolean ensureDemoMovie(ShowtimeEntity showtime, Map<String, MovieDetailsDto> sheets) {
        MovieDetailsDto sheet = sheets.get(showtime.getMovieTitle());
        if (showtime.getMovie() != null || sheet == null) {
            return false;
        }
        showtime.movie(SimulatorMapper.toMovieDetails(sheet));
        return true;
    }

    /** Sheets of demo/movies.json by movie title ({media} = the media base URL; keys starting with _ are notes). */
    Map<String, MovieDetailsDto> movieSheets() {
        Map<String, MovieDetailsDto> sheets = new HashMap<>();
        ObjectMapper json = new ObjectMapper();
        try (InputStream in = new ClassPathResource("demo/movies.json").getInputStream()) {
            JsonNode root = json.readTree(in);
            Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                if (field.getKey().startsWith("_")) {
                    continue;
                }
                MovieDetailsDto sheet = json.treeToValue(field.getValue(), MovieDetailsDto.class);
                if (sheet.getTrailerUrl() != null) {
                    sheet.setTrailerUrl(sheet.getTrailerUrl().replace("{media}", mediaBaseUrl));
                }
                sheets.put(field.getKey(), sheet);
            }
        } catch (IOException e) {
            log.warn("Demo movie sheets not loaded: " + e.getMessage());
        }
        return sheets;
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
