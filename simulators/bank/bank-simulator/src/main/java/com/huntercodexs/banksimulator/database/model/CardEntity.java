package com.huntercodexs.banksimulator.database.model;

import com.huntercodexs.banksimulator.domain.CardStatus;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Virtual debit card of an account (spec 043). The number and the CVV are never stored: only their HMACs (with a
 * secret of the bank), the last 4 digits and the expiry.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "bank_cards", uniqueConstraints = {
        @UniqueConstraint(name = "uk_bank_cards_public_id", columnNames = "publicId"),
        @UniqueConstraint(name = "uk_bank_cards_number", columnNames = "numberHash")})
public class CardEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36, columnDefinition = "char(36)")
    private String publicId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "accountId", nullable = false, foreignKey = @ForeignKey(name = "fk_bank_cards_account"))
    private AccountEntity account;

    @Column(nullable = false, length = 64, columnDefinition = "char(64)")
    private String numberHash;

    @Column(nullable = false, length = 4, columnDefinition = "char(4)")
    private String last4;

    @Column(nullable = false, length = 5, columnDefinition = "char(5)")
    private String expiry;

    @Column(nullable = false, length = 64, columnDefinition = "char(64)")
    private String cvvHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CardStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static CardEntity issue(AccountEntity account, String numberHash, String last4, String expiry,
                                   String cvvHash, LocalDateTime now) {
        CardEntity card = new CardEntity();
        card.publicId = UUID.randomUUID().toString();
        card.account = account;
        card.numberHash = numberHash;
        card.last4 = last4;
        card.expiry = expiry;
        card.cvvHash = cvvHash;
        card.status = CardStatus.ACTIVE;
        card.createdAt = now;
        return card;
    }

    public void block() {
        requireNotCanceled();
        status = CardStatus.BLOCKED;
    }

    public void unblock() {
        requireNotCanceled();
        status = CardStatus.ACTIVE;
    }

    public void cancel() {
        status = CardStatus.CANCELED;
    }

    private void requireNotCanceled() {
        if (status == CardStatus.CANCELED) {
            throw new IllegalStateException("card " + publicId + " is canceled");
        }
    }
}
