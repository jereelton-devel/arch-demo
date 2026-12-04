package com.huntercodexs.cinegate.authorizator.customer;

import com.huntercodexs.cinegate.authorizator.customer.model.CustomerCredentialEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public final class CustomerFixtures {

    public static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String PASSWORD = "secret123";
    public static final String HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

    private CustomerFixtures() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(CLOCK);
    }

    public static CustomerCredentialEntity pending(Long userId, String email) {
        CustomerCredentialEntity entity = CustomerCredentialEntity.pending(userId, email, HASH, now().minusDays(1));
        ReflectionTestUtils.setField(entity, "id", userId + 100);
        return entity;
    }

    public static CustomerCredentialEntity active(Long userId, String email) {
        CustomerCredentialEntity entity = pending(userId, email);
        entity.activate(now().minusHours(1));
        return entity;
    }
}
