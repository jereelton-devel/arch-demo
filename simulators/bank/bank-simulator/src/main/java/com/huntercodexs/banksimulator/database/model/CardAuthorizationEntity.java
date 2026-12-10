package com.huntercodexs.banksimulator.database.model;

import com.huntercodexs.banksimulator.domain.AuthorizationStatus;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Debit card authorization given to a merchant (spec 043): the purchase line of the statement and, after a refund,
 * the refund line. One per merchant reference (the charge of the cinema), so a repeated request is answered again.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "bank_card_authorizations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_bank_card_authorizations_code", columnNames = "authorizationCode"),
        @UniqueConstraint(name = "uk_bank_card_authorizations_reference",
                columnNames = {"merchantId", "merchantReference"})})
public class CardAuthorizationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10, columnDefinition = "char(10)")
    private String authorizationCode;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "cardId", nullable = false, foreignKey = @ForeignKey(name = "fk_bank_card_authorizations_card"))
    private CardEntity card;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "entryId", nullable = false, foreignKey = @ForeignKey(name = "fk_bank_card_authorizations_entry"))
    private EntryEntity entry;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "refundEntryId", foreignKey = @ForeignKey(name = "fk_bank_card_authorizations_refund"))
    private EntryEntity refundEntry;

    @Column(nullable = false, length = 32)
    private String merchantId;

    @Column(nullable = false, length = 64)
    private String merchantReference;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AuthorizationStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime refundedAt;

    public static CardAuthorizationEntity approve(String authorizationCode, CardEntity card, EntryEntity entry,
                                                  String merchantId, String merchantReference, LocalDateTime now) {
        CardAuthorizationEntity authorization = new CardAuthorizationEntity();
        authorization.authorizationCode = authorizationCode;
        authorization.card = card;
        authorization.entry = entry;
        authorization.merchantId = merchantId;
        authorization.merchantReference = merchantReference;
        authorization.amount = entry.getAmount();
        authorization.status = AuthorizationStatus.APPROVED;
        authorization.createdAt = now;
        return authorization;
    }

    public void refund(EntryEntity refundEntry, LocalDateTime now) {
        if (status != AuthorizationStatus.APPROVED) {
            throw new IllegalStateException("authorization " + authorizationCode + " already " + status);
        }
        this.refundEntry = refundEntry;
        this.status = AuthorizationStatus.REFUNDED;
        this.refundedAt = now;
    }
}
