package com.huntercodexs.banksimulator.service;

import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.database.repository.EntryRepository;
import com.huntercodexs.banksimulator.domain.EndToEndId;
import com.huntercodexs.banksimulator.domain.EntryStatus;
import com.huntercodexs.banksimulator.domain.ReturnReason;
import com.huntercodexs.banksimulator.dto.BankMapper;
import com.huntercodexs.banksimulator.dto.PixPaymentDto;
import com.huntercodexs.banksimulator.dto.PixPaymentRequestDto;
import com.huntercodexs.banksimulator.dto.PixPreviewDto;
import com.huntercodexs.banksimulator.pix.NoticeResult;
import com.huntercodexs.banksimulator.pix.ReceiverCharge;
import com.huntercodexs.banksimulator.pix.ReceiverClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * PIX paid by the customer in the simulated bank (spec 042): look up the charge at the receiver, confirm with the
 * password, debit, tell the receiver (signed notice). Refused by the receiver -> the money returns; no answer -> sent
 * again by the job, and returned after max-notices attempts.
 */
@Slf4j
@Service
public class PixService {

    static final int MAX_KEY_LENGTH = 64;

    @Autowired
    EntryRepository entries;

    @Autowired
    SessionService sessions;

    @Autowired
    ReceiverClient receiver;

    @Autowired
    Ledger ledger;

    @Autowired
    Clock clock;

    @Value("${bank.pix.notice-retry-seconds:30}")
    long retrySeconds = 30;

    @Value("${bank.pix.max-notices:10}")
    int maxNotices = 10;

    public PixPreviewDto preview(String pixCode) {
        return BankMapper.toPreview(payable(pixCode));
    }

    public PixPaymentDto pay(AccountEntity account, String idempotencyKey, PixPaymentRequestDto request) {
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty() || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new ApiException(ApiError.IDEMPOTENCY_KEY_REQUIRED);
        }
        Optional<EntryEntity> repeated = entries.findByAccountAndIdempotencyKey(account, idempotencyKey);
        if (repeated.isPresent()) {
            return BankMapper.toPayment(repeated.get());
        }
        sessions.checkPassword(account, request.getPassword(), ApiError.WRONG_PASSWORD);
        String code = request.getPixCode().trim();
        ReceiverCharge charge = payable(code);
        LocalDateTime now = now();
        EntryEntity entry;
        try {
            entry = ledger.pixOut(account.getId(), idempotencyKey, code, charge.getReceiverName(),
                    charge.getDescription(), charge.getAmount(), EndToEndId.next(now), now);
        } catch (DataIntegrityViolationException e) {
            /*the same Idempotency-Key at the same time: the other request won*/
            return entries.findByAccountAndIdempotencyKey(account, idempotencyKey).map(BankMapper::toPayment)
                    .orElseThrow(() -> e);
        }
        log.info("PIX " + entry.getEndToEndId() + " of " + entry.getAmount() + " to " + entry.getCounterparty());
        return BankMapper.toPayment(notice(entry));
    }

    /** Job: the PIX whose receiver did not answer yet are told again. Returns how many were sent. */
    public int retryNotices() {
        int sent = 0;
        for (EntryEntity entry : entries.findByStatusAndNextNoticeAtLessThanEqual(EntryStatus.PENDING_NOTICE, now())) {
            notice(entry);
            sent++;
        }
        return sent;
    }

    private EntryEntity notice(EntryEntity entry) {
        NoticeResult result = receiver.notice(entry);
        LocalDateTime now = now();
        switch (result.getOutcome()) {
            case ACCEPTED:
                return ledger.settle(entry.getId(), now);
            case REFUSED:
                return ledger.returnPix(entry.getId(), result.getReason(), now);
            default:
                int attempts = ledger.noticeFailed(entry.getId(), now, retrySeconds);
                if (attempts >= maxNotices) {
                    log.warn("PIX " + entry.getEndToEndId() + ": receiver never answered, money returned");
                    return ledger.returnPix(entry.getId(), ReturnReason.RECEIVER_UNAVAILABLE, now);
                }
                return entries.findById(entry.getId()).orElse(entry);
        }
    }

    private ReceiverCharge payable(String pixCode) {
        ReceiverCharge charge = receiver.lookup(pixCode);
        if (!charge.isPayable(now())) {
            throw new ApiException(ApiError.PIX_NOT_PAYABLE);
        }
        return charge;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }
}
