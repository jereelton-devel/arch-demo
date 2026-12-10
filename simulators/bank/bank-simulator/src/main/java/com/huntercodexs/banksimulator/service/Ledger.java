package com.huntercodexs.banksimulator.service;

import com.huntercodexs.banksimulator.card.Merchant;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.CardAuthorizationEntity;
import com.huntercodexs.banksimulator.database.model.CardEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.database.repository.AccountRepository;
import com.huntercodexs.banksimulator.database.repository.CardAuthorizationRepository;
import com.huntercodexs.banksimulator.database.repository.CardRepository;
import com.huntercodexs.banksimulator.database.repository.EntryRepository;
import com.huntercodexs.banksimulator.domain.ReturnReason;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Movements of the accounts, each one atomic (balance and statement line together; the @Version of the account
 * stops a double debit). Separate bean so that the transactions apply when called by the services and the job.
 */
@Component
public class Ledger {

    @Autowired
    AccountRepository accounts;

    @Autowired
    EntryRepository entries;

    @Autowired
    CardRepository cards;

    @Autowired
    CardAuthorizationRepository authorizations;

    /** Debits the account and records the PIX sent, waiting for the notice (14013 when the balance is short). */
    @Transactional
    public EntryEntity pixOut(Long accountId, String idempotencyKey, String pixCode, String receiverName,
                              String description, BigDecimal amount, String endToEndId, LocalDateTime now) {
        AccountEntity account = accounts.findById(accountId).orElseThrow(IllegalStateException::new);
        account.debit(amount);
        accounts.save(account);
        return entries.save(EntryEntity.pixOut(account, idempotencyKey, pixCode, receiverName, description, amount,
                endToEndId, now));
    }

    @Transactional
    public EntryEntity deposit(Long accountId, BigDecimal amount, LocalDateTime now) {
        AccountEntity account = accounts.findById(accountId).orElseThrow(IllegalStateException::new);
        account.credit(amount);
        accounts.save(account);
        return entries.save(EntryEntity.deposit(account, amount, now));
    }

    @Transactional
    public EntryEntity settle(Long entryId, LocalDateTime now) {
        EntryEntity entry = entries.findById(entryId).orElseThrow(IllegalStateException::new);
        entry.noticeSent();
        entry.settle(now);
        return entries.save(entry);
    }

    /** The receiver refused the PIX (or never answered): the money comes back to the account. */
    @Transactional
    public EntryEntity returnPix(Long entryId, ReturnReason reason, LocalDateTime now) {
        EntryEntity entry = entries.findById(entryId).orElseThrow(IllegalStateException::new);
        entry.returnWith(reason, now);
        AccountEntity account = accounts.findById(entry.getAccount().getId()).orElseThrow(IllegalStateException::new);
        account.credit(entry.getAmount());
        accounts.save(account);
        entries.save(EntryEntity.pixReturn(entry, now));
        return entries.save(entry);
    }

    /**
     * Purchase with the debit card (spec 043): debit, statement line and the authorization together (14013 when the
     * balance is short, nothing saved).
     */
    @Transactional
    public CardAuthorizationEntity cardDebit(Long cardId, Merchant merchant, String reference, String description,
                                             BigDecimal amount, String authorizationCode, LocalDateTime now) {
        CardEntity card = cards.findById(cardId).orElseThrow(IllegalStateException::new);
        AccountEntity account = accounts.findById(card.getAccount().getId()).orElseThrow(IllegalStateException::new);
        account.debit(amount);
        accounts.save(account);
        EntryEntity entry = entries.save(EntryEntity.cardDebit(account, merchant.getName(), description, amount, now));
        return authorizations.save(CardAuthorizationEntity.approve(authorizationCode, card, entry, merchant.getId(),
                reference, now));
    }

    /** The merchant gave the money of a debit card purchase back. */
    @Transactional
    public CardAuthorizationEntity cardRefund(Long authorizationId, LocalDateTime now) {
        CardAuthorizationEntity authorization = authorizations.findById(authorizationId)
                .orElseThrow(IllegalStateException::new);
        EntryEntity purchase = authorization.getEntry();
        AccountEntity account = accounts.findById(purchase.getAccount().getId()).orElseThrow(IllegalStateException::new);
        account.credit(purchase.getAmount());
        accounts.save(account);
        authorization.refund(entries.save(EntryEntity.cardRefund(account, purchase, now)), now);
        return authorizations.save(authorization);
    }

    /** The receiver did not answer: returns the attempts so far. */
    @Transactional
    public int noticeFailed(Long entryId, LocalDateTime now, long retrySeconds) {
        EntryEntity entry = entries.findById(entryId).orElseThrow(IllegalStateException::new);
        int attempts = entry.noticeFailed(now, retrySeconds);
        entries.save(entry);
        return attempts;
    }
}
