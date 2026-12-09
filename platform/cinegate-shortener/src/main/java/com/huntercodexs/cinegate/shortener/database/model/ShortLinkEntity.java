package com.huntercodexs.cinegate.shortener.database.model;

import com.huntercodexs.cinegate.shortener.domain.ShortCode;
import com.huntercodexs.cinegate.shortener.domain.TargetUrl;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Index;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * A short link (spec 041). The code is the only identifier that leaves the database (spec 025): the internal id
 * stays here. No owner, IP or user agent is kept (LGPD, R7); the clicks are only counted.
 */
@Getter
@Entity
@Table(name = "short_links",
        uniqueConstraints = @UniqueConstraint(name = "uk_short_links_code", columnNames = "code"),
        indexes = @Index(name = "idx_short_links_expires_at", columnList = "expiresAt"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShortLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, columnDefinition = "char(12)")
    private String code;

    @Column(nullable = false, updatable = false, length = TargetUrl.MAX_LENGTH)
    private String targetUrl;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private long clickCount;

    private LocalDateTime lastClickedAt;

    public static ShortLinkEntity create(ShortCode code, TargetUrl target, LocalDateTime now, Duration ttl) {
        ShortLinkEntity link = new ShortLinkEntity();
        link.code = code.value();
        link.targetUrl = target.value();
        link.createdAt = now;
        link.expiresAt = now.plus(ttl);
        return link;
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }
}
