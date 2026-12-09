package com.huntercodexs.cinegate.users.database.model;

import com.huntercodexs.cinegate.users.domain.AccountTokenPurpose;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Token of an account link (spec 017): password reset or e-mail change. Only the SHA-256 of the token is stored; it
 * is single use and expires. A new request invalidates the open tokens of the same purpose.
 */
@Getter
@NoArgsConstructor
@Entity(name = "user_account_tokens")
@Table(name = "user_account_tokens",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_account_tokens_token", columnNames = "tokenHash"),
        indexes = @Index(name = "ix_user_account_tokens_user", columnList = "userId,purpose"))
public class AccountTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /*internal id of the user (same database)*/
    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountTokenPurpose purpose;

    @Column(nullable = false, length = 64, columnDefinition = "char(64) not null")
    private String tokenHash;

    /*EMAIL_CHANGE only: the e-mail this token confirms*/
    @Column(length = 160)
    private String newEmail;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    /*Set when the token is used or invalidated by a new request or a cancel*/
    @Column
    private LocalDateTime usedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static AccountTokenEntity issue(Long userId, AccountTokenPurpose purpose, String tokenHash, String newEmail,
                                           LocalDateTime now, Duration ttl) {
        if (userId == null || purpose == null || tokenHash == null || !tokenHash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("User, purpose and token hash (SHA-256 hex) are required");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("Token validity must be positive");
        }
        if ((purpose == AccountTokenPurpose.EMAIL_CHANGE) == (newEmail == null)) {
            throw new IllegalArgumentException("The new email goes only, and always, with an e-mail change");
        }
        AccountTokenEntity entity = new AccountTokenEntity();
        entity.userId = userId;
        entity.purpose = purpose;
        entity.tokenHash = tokenHash;
        entity.newEmail = newEmail;
        entity.createdAt = now;
        entity.expiresAt = now.plus(ttl);
        return entity;
    }

    public boolean isUsable(LocalDateTime now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    /*Consumes the token (also used to invalidate it); idempotent*/
    public void use(LocalDateTime now) {
        if (usedAt == null) {
            usedAt = now;
        }
    }
}
