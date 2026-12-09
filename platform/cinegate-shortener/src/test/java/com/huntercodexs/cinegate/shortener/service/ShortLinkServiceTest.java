package com.huntercodexs.cinegate.shortener.service;

import com.huntercodexs.cinegate.shortener.ShortLinkFixtures;
import com.huntercodexs.cinegate.shortener.config.error.ApiException;
import com.huntercodexs.cinegate.shortener.database.model.ShortLinkEntity;
import com.huntercodexs.cinegate.shortener.domain.ShortCode;
import com.huntercodexs.cinegate.shortener.dto.ShortLinkRequestDto;
import com.huntercodexs.cinegate.shortener.dto.ShortLinkResponseDto;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Optional;

import static com.huntercodexs.cinegate.shortener.ShortLinkFixtures.APP;
import static com.huntercodexs.cinegate.shortener.ShortLinkFixtures.NOW;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ShortLinkServiceTest {

    private static final String TARGET = APP + "/account/verify?token=abc";

    private ShortLinkFixtures f;

    @Before
    public void setUp() {
        f = new ShortLinkFixtures();
    }

    private ShortLinkResponseDto create(String target, long ttlSeconds) {
        return f.service.create(new ShortLinkRequestDto(target, ttlSeconds));
    }

    private static void expectError(int errorCode, Runnable call) {
        try {
            call.run();
            fail("expected " + errorCode);
        } catch (ApiException e) {
            assertEquals(errorCode, e.getErrorCode());
        }
    }

    @Test
    public void createsALinkWithTheValidity() {
        ShortLinkResponseDto link = create(TARGET, 86400);

        assertTrue(ShortCode.isValid(link.getCode()));
        assertEquals("http://localhost:33001/s/" + link.getCode(), link.getShortUrl());
        assertEquals(LocalDateTime.of(2026, 12, 10, 12, 0), link.getExpiresAt());
        ShortLinkEntity stored = f.table.get(link.getCode());
        assertEquals(TARGET, stored.getTargetUrl());
        assertEquals(LocalDateTime.of(2026, 12, 9, 12, 0), stored.getCreatedAt());
        assertEquals(0, stored.getClickCount());
    }

    @Test
    public void eachCallCreatesANewCode() {
        assertFalse(create(TARGET, 3600).getCode().equals(create(TARGET, 3600).getCode()));
        assertEquals(2, f.table.size());
    }

    @Test
    public void rejectsATargetOutOfTheAllowedOrigins() {
        expectError(13001, () -> create("http://evil.com/account/verify?token=abc", 3600));
        expectError(13001, () -> create("http://localhost:4200@evil.com/", 3600));
        assertTrue(f.table.isEmpty());
    }

    @Test
    public void acceptsEveryConfiguredOrigin() {
        create("https://app.cinegate.com/orders", 3600);
    }

    @Test
    public void rejectsAValidityOutOfTheRange() {
        expectError(13002, () -> create(TARGET, 59));
        expectError(13002, () -> create(TARGET, 0));
        expectError(13002, () -> create(TARGET, -1));
        expectError(13002, () -> create(TARGET, 30L * 86400 + 1));
        create(TARGET, 60);
        create(TARGET, 30L * 86400);
    }

    @Test
    public void drawsAnotherCodeOnCollision() {
        f.table.put("AAAAAAAAAAAA", ShortLinkEntity.create(ShortCode.of("AAAAAAAAAAAA"),
                com.huntercodexs.cinegate.shortener.domain.TargetUrl.of(TARGET, Arrays.asList(APP)),
                LocalDateTime.of(2026, 12, 9, 0, 0), java.time.Duration.ofDays(1)));
        Iterator<String> codes = Arrays.asList("AAAAAAAAAAAA", "BBBBBBBBBBBB").iterator();
        f.service.codes = () -> ShortCode.of(codes.next());

        assertEquals("BBBBBBBBBBBB", create(TARGET, 3600).getCode());
    }

    @Test
    public void raceOnTheUniqueCodeDrawsAnotherOne() {
        Iterator<String> codes = Arrays.asList("AAAAAAAAAAAA", "BBBBBBBBBBBB").iterator();
        f.service.codes = () -> ShortCode.of(codes.next());
        when(f.repository.saveAndFlush(any(ShortLinkEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uk_short_links_code"))
                .thenAnswer(i -> i.getArgument(0));

        assertEquals("BBBBBBBBBBBB", create(TARGET, 3600).getCode());
    }

    @Test
    public void givesUpAfterTheMaximumAttempts() {
        f.table.put("AAAAAAAAAAAA", null);
        f.service.codes = () -> ShortCode.of("AAAAAAAAAAAA");
        expectError(13003, () -> create(TARGET, 3600));
    }

    @Test
    public void resolvesAndCountsTheClick() {
        String code = create(TARGET, 3600).getCode();

        assertEquals(Optional.of(TARGET), f.service.resolve(code, true));
        assertEquals(Optional.of(TARGET), f.service.resolve(code, true));

        assertEquals(2, f.table.get(code).getClickCount());
        assertEquals(LocalDateTime.of(2026, 12, 9, 12, 0), f.table.get(code).getLastClickedAt());
    }

    @Test
    public void headDoesNotCountTheClick() {
        String code = create(TARGET, 3600).getCode();
        assertEquals(Optional.of(TARGET), f.service.resolve(code, false));
        assertEquals(0, f.table.get(code).getClickCount());
        assertNull(f.table.get(code).getLastClickedAt());
    }

    @Test
    public void linkIsNotSingleUseButExpires() {
        String code = create(TARGET, 3600).getCode();
        f.at(NOW.plusSeconds(3599));
        assertTrue(f.service.resolve(code, true).isPresent());
        f.at(NOW.plusSeconds(3600));
        assertFalse(f.service.resolve(code, true).isPresent());
        assertEquals(1, f.table.get(code).getClickCount());
    }

    @Test
    public void unknownOrMalformedCodeIsEmptyWithoutTouchingTheDatabase() {
        assertFalse(f.service.resolve("ZZZZZZZZZZZZ", true).isPresent());
        assertFalse(f.service.resolve("../admin", true).isPresent());
        assertFalse(f.service.resolve(null, true).isPresent());
        verify(f.repository, never()).findByCode("../admin");
    }

    @Test
    public void purgesOnlyTheLinksExpiredForMoreThanTheDelay() {
        String old = create(TARGET, 3600).getCode();
        String recent = create(TARGET, 86400).getCode();
        f.at(NOW.plusSeconds(3600 + 24 * 3600));
        assertEquals(0, f.service.purgeExpired());
        f.at(NOW.plusSeconds(3600 + 24 * 3600 + 1));

        assertEquals(1, f.service.purgeExpired());
        assertFalse(f.table.containsKey(old));
        assertTrue(f.table.containsKey(recent));
    }

    @Test
    public void parsesTheConfiguredOrigins() {
        assertEquals(2, ShortLinkService.parseOrigins(" http://localhost:4200/ , HTTPS://App.CineGate.com:443,").size());
        assertTrue(ShortLinkService.parseOrigins("http://localhost:4200/").contains("http://localhost:4200"));
    }
}
