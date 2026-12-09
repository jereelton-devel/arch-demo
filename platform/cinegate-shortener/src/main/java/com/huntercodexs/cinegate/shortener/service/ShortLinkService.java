package com.huntercodexs.cinegate.shortener.service;

import com.huntercodexs.cinegate.shortener.config.error.ApiError;
import com.huntercodexs.cinegate.shortener.config.error.ApiException;
import com.huntercodexs.cinegate.shortener.database.model.ShortLinkEntity;
import com.huntercodexs.cinegate.shortener.database.repository.ShortLinkRepository;
import com.huntercodexs.cinegate.shortener.domain.ShortCode;
import com.huntercodexs.cinegate.shortener.domain.TargetUrl;
import com.huntercodexs.cinegate.shortener.dto.ShortLinkRequestDto;
import com.huntercodexs.cinegate.shortener.dto.ShortLinkResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Short links (spec 041): created only by the internal route, resolved by the public path {@code /s/{code}}.
 */
@Slf4j
@Service
public class ShortLinkService {

    static final int MAX_ATTEMPTS = 5;

    private final ShortLinkRepository links;
    private final Clock clock;
    private final String publicBaseUrl;
    private final Set<String> allowedOrigins;
    private final Duration minTtl;
    private final Duration maxTtl;
    private final Duration purgeAfter;
    Supplier<ShortCode> codes = ShortCode::generate;

    public ShortLinkService(ShortLinkRepository links, Clock clock,
                            @Value("${shortener.public-base-url}") String publicBaseUrl,
                            @Value("${shortener.allowed-target-origins}") String allowedOrigins,
                            @Value("${shortener.min-ttl-seconds}") long minTtlSeconds,
                            @Value("${shortener.max-ttl-days}") long maxTtlDays,
                            @Value("${shortener.purge-after-hours}") long purgeAfterHours) {
        this.links = links;
        this.clock = clock;
        this.publicBaseUrl = publicBaseUrl;
        this.allowedOrigins = parseOrigins(allowedOrigins);
        this.minTtl = Duration.ofSeconds(minTtlSeconds);
        this.maxTtl = Duration.ofDays(maxTtlDays);
        this.purgeAfter = Duration.ofHours(purgeAfterHours);
    }

    /*the @Value of Boot 2.0 does not split a list: comma separated, normalized as the origin of a target*/
    static Set<String> parseOrigins(String origins) {
        return Collections.unmodifiableSet(Arrays.stream(origins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .map(TargetUrl::originOf)
                .collect(Collectors.toSet()));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    public ShortLinkResponseDto create(ShortLinkRequestDto request) {
        TargetUrl target;
        try {
            target = TargetUrl.of(request.getTargetUrl(), allowedOrigins);
        } catch (IllegalArgumentException invalid) {
            throw new ApiException(ApiError.TARGET_NOT_ALLOWED);
        }
        Duration ttl = Duration.ofSeconds(request.getTtlSeconds());
        if (ttl.compareTo(minTtl) < 0 || ttl.compareTo(maxTtl) > 0) {
            throw new ApiException(ApiError.INVALID_VALIDITY);
        }
        LocalDateTime now = now();
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            ShortCode code = codes.get();
            if (links.existsByCode(code.value())) {
                continue;
            }
            try {
                ShortLinkEntity link = links.saveAndFlush(ShortLinkEntity.create(code, target, now, ttl));
                log.info("Short link " + code + " created, expires at " + link.getExpiresAt());
                return new ShortLinkResponseDto(code.value(), publicBaseUrl + code.value(), link.getExpiresAt());
            } catch (DataIntegrityViolationException collision) {
                log.warn("Short code collision, drawing another one");
            }
        }
        throw new ApiException(ApiError.CODE_NOT_GENERATED);
    }

    /**
     * Target of a code that exists and has not expired; empty for anything else (malformed, unknown or expired), with no
     * hint of which. Counts the click when {@code countClick} (GET; HEAD only checks).
     */
    public Optional<String> resolve(String code, boolean countClick) {
        if (!ShortCode.isValid(code)) {
            return Optional.empty();
        }
        LocalDateTime now = now();
        Optional<ShortLinkEntity> link = links.findByCode(code).filter(found -> !found.isExpired(now));
        if (link.isPresent() && countClick) {
            links.registerClick(link.get().getId(), now);
        }
        return link.map(ShortLinkEntity::getTargetUrl);
    }

    /** Deletes the links expired for more than {@code purge-after-hours} (the target may carry a token). */
    public int purgeExpired() {
        int deleted = links.deleteExpiredBefore(now().minus(purgeAfter));
        if (deleted > 0) {
            log.info(deleted + " expired short link(s) deleted");
        }
        return deleted;
    }
}
