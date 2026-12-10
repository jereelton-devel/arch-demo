package com.huntercodexs.banksimulator.service;

import com.huntercodexs.banksimulator.config.error.ApiError;
import com.huntercodexs.banksimulator.config.error.ApiException;
import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.repository.AccountRepository;
import com.huntercodexs.banksimulator.database.repository.EntryRepository;
import com.huntercodexs.banksimulator.domain.Amounts;
import com.huntercodexs.banksimulator.dto.AccountDto;
import com.huntercodexs.banksimulator.dto.BankMapper;
import com.huntercodexs.banksimulator.dto.EntryDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/** Balance, statement and the demo deposit of the account of the session (spec 042). */
@Service
public class AccountService {

    static final int MAX_PAGE_SIZE = 50;

    @Autowired
    AccountRepository accounts;

    @Autowired
    EntryRepository entries;

    @Autowired
    Ledger ledger;

    @Autowired
    Clock clock;

    @Value("${bank.demo.max-deposit:1000.00}")
    BigDecimal maxDeposit = new BigDecimal("1000.00");

    public AccountDto me(AccountEntity account) {
        return BankMapper.toDto(accounts.findById(account.getId()).orElse(account));
    }

    public Page<EntryDto> statement(AccountEntity account, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(ApiError.INVALID_DATA, ApiError.INVALID_DATA.getMessage() + " [page, size]");
        }
        return entries.findByAccountOrderByCreatedAtDescIdDesc(account, PageRequest.of(page, size))
                .map(BankMapper::toDto);
    }

    /** Demo money (the bank app button "Adicionar saldo de demonstração"): up to max-deposit at a time. */
    public EntryDto deposit(AccountEntity account, BigDecimal amount) {
        BigDecimal value;
        try {
            value = Amounts.of(amount);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ApiError.INVALID_AMOUNT);
        }
        if (value.compareTo(maxDeposit) > 0) {
            throw new ApiException(ApiError.INVALID_AMOUNT, ApiError.INVALID_AMOUNT.getMessage() + " [at most "
                    + maxDeposit.toPlainString() + "]");
        }
        return BankMapper.toDto(ledger.deposit(account.getId(), value, LocalDateTime.now(clock).withNano(0)));
    }
}
