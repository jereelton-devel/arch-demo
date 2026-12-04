package com.huntercodexs.cinegate.users.database.model;

import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Email verification token of a self sign-up (spec 015). Only the SHA-256 of the token is stored; the token is
 * single use and expires. A resend invalidates the previous tokens of the user.
 */
@Getter
@NoArgsConstructor
@Entity(name = "user_email_verifications")
@Table(name = "user_email_verifications",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_email_verifications_token", columnNames = "tokenHash"),
        indexes = @Index(name = "ix_user_email_verifications_user", columnList = "userId"))
public class EmailVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 64, columnDefinition = "char(64) not null")
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    /*Set when the token is used or invalidated by a resend*/
    @Column
    private LocalDateTime usedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static EmailVerificationEntity issue(Long userId, String tokenHash, LocalDateTime now, Duration ttl) {
        if (userId == null || tokenHash == null || !tokenHash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("User and token hash (SHA-256 hex) are required");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("Token validity must be positive");
        }
        EmailVerificationEntity entity = new EmailVerificationEntity();
        entity.userId = userId;
        entity.tokenHash = tokenHash;
        entity.createdAt = now;
        entity.expiresAt = now.plus(ttl);
        return entity;
    }

    public boolean isUsable(LocalDateTime now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    /*Consumes the token (also used to invalidate it on resend); idempotent*/
    public void use(LocalDateTime now) {
        if (usedAt == null) {
            usedAt = now;
        }
    }
}
