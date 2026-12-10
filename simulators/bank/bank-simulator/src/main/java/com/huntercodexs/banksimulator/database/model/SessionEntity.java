package com.huntercodexs.banksimulator.database.model;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;

/** Session of the bank app: only the SHA-256 of the token is kept. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "bank_sessions", uniqueConstraints =
        @UniqueConstraint(name = "uk_bank_sessions_token", columnNames = "tokenHash"))
public class SessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    @JoinColumn(name = "accountId", nullable = false, foreignKey = @ForeignKey(name = "fk_bank_sessions_account"))
    private AccountEntity account;

    @Column(nullable = false, length = 64, columnDefinition = "char(64)")
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static SessionEntity open(AccountEntity account, String tokenHash, LocalDateTime now, long minutes) {
        SessionEntity session = new SessionEntity();
        session.account = account;
        session.tokenHash = tokenHash;
        session.createdAt = now;
        session.expiresAt = now.plusMinutes(minutes);
        return session;
    }

    public boolean isActive(LocalDateTime now) {
        return now.isBefore(expiresAt);
    }
}
