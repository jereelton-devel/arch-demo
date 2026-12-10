package com.huntercodexs.banksimulator.database.model;

import com.huntercodexs.banksimulator.domain.EntryKind;
import com.huntercodexs.banksimulator.domain.EntryStatus;
import com.huntercodexs.banksimulator.domain.ReturnReason;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Line of the statement of an account (spec 042). A PIX sent keeps what the receiver needs to be told again (code,
 * amount, end-to-end id) and the retries of the notice.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "bank_entries", uniqueConstraints = {
        @UniqueConstraint(name = "uk_bank_entries_public_id", columnNames = "publicId"),
        @UniqueConstraint(name = "uk_bank_entries_end_to_end", columnNames = "endToEndId"),
        @UniqueConstraint(name = "uk_bank_entries_idempotency", columnNames = {"accountId", "idempotencyKey"})},
        indexes = @Index(name = "idx_bank_entries_notice", columnList = "status, nextNoticeAt"))
public class EntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36, columnDefinition = "char(36)")
    private String publicId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "accountId", nullable = false, foreignKey = @ForeignKey(name = "fk_bank_entries_account"))
    private AccountEntity account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EntryKind kind;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(length = 120)
    private String counterparty;

    @Column(length = 160)
    private String description;

    @Column(length = 200)
    private String pixCode;

    @Column(length = 32)
    private String endToEndId;

    @Column(length = 64)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private EntryStatus status;

    @Enumerated(EnumType.STRING)
    @Column(length = 24)
    private ReturnReason returnReason;

    @Column(nullable = false)
    private int noticeAttempts;

    private LocalDateTime nextNoticeAt;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private static EntryEntity create(AccountEntity account, EntryKind kind, BigDecimal amount, EntryStatus status,
                                      LocalDateTime now) {
        EntryEntity entry = new EntryEntity();
        entry.publicId = UUID.randomUUID().toString();
        entry.account = account;
        entry.kind = kind;
        entry.amount = amount;
        entry.status = status;
        entry.createdAt = now;
        entry.updatedAt = now;
        return entry;
    }

    /** PIX sent (already debited): waits for the notice to the receiver. */
    public static EntryEntity pixOut(AccountEntity account, String idempotencyKey, String pixCode, String receiverName,
                                     String description, BigDecimal amount, String endToEndId, LocalDateTime now) {
        EntryEntity entry = create(account, EntryKind.PIX_OUT, amount, EntryStatus.PENDING_NOTICE, now);
        entry.idempotencyKey = idempotencyKey;
        entry.pixCode = pixCode;
        entry.counterparty = receiverName;
        entry.description = description;
        entry.endToEndId = endToEndId;
        entry.nextNoticeAt = now;
        return entry;
    }

    /** The money of a PIX that came back. */
    public static EntryEntity pixReturn(EntryEntity original, LocalDateTime now) {
        EntryEntity entry = create(original.account, EntryKind.PIX_RETURN, original.amount, EntryStatus.SETTLED, now);
        entry.counterparty = original.counterparty;
        entry.description = original.description;
        entry.returnReason = original.returnReason;
        return entry;
    }

    /** Purchase with the debit card (spec 043), already debited. */
    public static EntryEntity cardDebit(AccountEntity account, String merchantName, String description,
                                        BigDecimal amount, LocalDateTime now) {
        EntryEntity entry = create(account, EntryKind.CARD_DEBIT, amount, EntryStatus.SETTLED, now);
        entry.counterparty = merchantName;
        entry.description = description;
        return entry;
    }

    /**
     * The money of a debit card purchase given back by the merchant. The purchase may be a lazy proxy (read from the
     * authorization): only its getters, never its fields.
     */
    public static EntryEntity cardRefund(AccountEntity account, EntryEntity purchase, LocalDateTime now) {
        EntryEntity entry = create(account, EntryKind.CARD_REFUND, purchase.getAmount(), EntryStatus.SETTLED, now);
        entry.counterparty = purchase.getCounterparty();
        entry.description = purchase.getDescription();
        return entry;
    }

    public static EntryEntity deposit(AccountEntity account, BigDecimal amount, LocalDateTime now) {
        return create(account, EntryKind.DEPOSIT, amount, EntryStatus.SETTLED, now);
    }

    public void settle(LocalDateTime now) {
        changeTo(EntryStatus.SETTLED, now);
        nextNoticeAt = null;
    }

    public void returnWith(ReturnReason reason, LocalDateTime now) {
        changeTo(EntryStatus.RETURNED, now);
        returnReason = reason;
        nextNoticeAt = null;
    }

    /** The receiver did not answer this notice; returns the attempts made so far. */
    public int noticeFailed(LocalDateTime now, long retrySeconds) {
        noticeAttempts++;
        nextNoticeAt = now.plusSeconds(retrySeconds);
        updatedAt = now;
        return noticeAttempts;
    }

    public void noticeSent() {
        noticeAttempts++;
    }

    private void changeTo(EntryStatus target, LocalDateTime now) {
        if (!status.canChangeTo(target)) {
            throw new IllegalStateException("entry " + publicId + " cannot change from " + status + " to " + target);
        }
        status = target;
        updatedAt = now;
    }
}
