package com.huntercodexs.cinegate.shortener;

import com.huntercodexs.cinegate.shortener.database.model.ShortLinkEntity;
import com.huntercodexs.cinegate.shortener.database.repository.ShortLinkRepository;
import com.huntercodexs.cinegate.shortener.service.ShortLinkService;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/*real ShortLinkService over an in-memory repository and a fixed clock (2026-12-09T12:00:00Z)*/
public class ShortLinkFixtures {

    public static final String BASE = "http://localhost:33001/s/";
    public static final String APP = "http://localhost:4200";
    public static final String EXPIRED = "http://localhost:4200/link-expired";
    public static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");

    public final Map<String, ShortLinkEntity> table = new LinkedHashMap<>();
    public final ShortLinkRepository repository = mock(ShortLinkRepository.class);
    public final AtomicLong ids = new AtomicLong(100);
    public ShortLinkService service;
    public Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    public ShortLinkFixtures() {
        when(repository.findByCode(anyString())).thenAnswer(i -> Optional.ofNullable(table.get(i.<String>getArgument(0))));
        when(repository.existsByCode(anyString())).thenAnswer(i -> table.containsKey(i.<String>getArgument(0)));
        when(repository.saveAndFlush(any(ShortLinkEntity.class))).thenAnswer(i -> {
            ShortLinkEntity link = i.getArgument(0);
            ReflectionTestUtils.setField(link, "id", ids.incrementAndGet());
            table.put(link.getCode(), link);
            return link;
        });
        when(repository.registerClick(anyLong(), any(LocalDateTime.class))).thenAnswer(i -> {
            for (ShortLinkEntity link : table.values()) {
                if (link.getId().equals(i.getArgument(0))) {
                    ReflectionTestUtils.setField(link, "clickCount", link.getClickCount() + 1);
                    ReflectionTestUtils.setField(link, "lastClickedAt", i.getArgument(1));
                    return 1;
                }
            }
            return 0;
        });
        when(repository.deleteExpiredBefore(any(LocalDateTime.class))).thenAnswer(i -> {
            LocalDateTime limit = i.getArgument(0);
            int before = table.size();
            table.values().removeIf(link -> link.getExpiresAt().isBefore(limit));
            return before - table.size();
        });
        build();
    }

    public void build() {
        service = new ShortLinkService(repository, clock, BASE, APP + ", https://app.cinegate.com", 60, 30, 24);
    }

    /*moves the clock (rebuilds the service, keeping the table)*/
    public void at(Instant instant) {
        clock = Clock.fixed(instant, ZoneOffset.UTC);
        build();
    }
}
