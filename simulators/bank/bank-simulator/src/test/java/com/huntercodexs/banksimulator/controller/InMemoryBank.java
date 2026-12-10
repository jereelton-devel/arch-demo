package com.huntercodexs.banksimulator.controller;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.CardAuthorizationEntity;
import com.huntercodexs.banksimulator.database.model.CardEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.database.model.SessionEntity;
import com.huntercodexs.banksimulator.database.repository.AccountRepository;
import com.huntercodexs.banksimulator.database.repository.CardAuthorizationRepository;
import com.huntercodexs.banksimulator.database.repository.CardRepository;
import com.huntercodexs.banksimulator.database.repository.EntryRepository;
import com.huntercodexs.banksimulator.database.repository.SessionRepository;
import com.huntercodexs.banksimulator.domain.CardStatus;
import com.huntercodexs.banksimulator.domain.EntryStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Repositories of the bank kept in lists (no database), as the flow tests of the CineGate services do. */
class InMemoryBank {

    final List<AccountEntity> accountRows = new ArrayList<>();
    final List<SessionEntity> sessionRows = new ArrayList<>();
    final List<EntryEntity> entryRows = new ArrayList<>();
    final AccountRepository accounts = mock(AccountRepository.class);
    final SessionRepository sessions = mock(SessionRepository.class);
    final EntryRepository entries = mock(EntryRepository.class);
    final List<CardEntity> cardRows = new ArrayList<>();
    final List<CardAuthorizationEntity> authorizationRows = new ArrayList<>();
    final CardRepository cards = mock(CardRepository.class);
    final CardAuthorizationRepository authorizations = mock(CardAuthorizationRepository.class);
    private long ids = 1;

    InMemoryBank() {
        when(accounts.save(any())).thenAnswer(call -> store(accountRows, call.getArgument(0)));
        when(accounts.findById(any())).thenAnswer(call -> byId(accountRows, call.getArgument(0)));
        when(accounts.findByBranchAndNumber(any(), any())).thenAnswer(call -> accountRows.stream()
                .filter(a -> a.getBranch().equals(call.getArgument(0)) && a.getNumber().equals(call.getArgument(1)))
                .findFirst());

        when(sessions.save(any())).thenAnswer(call -> store(sessionRows, call.getArgument(0)));
        when(sessions.findByTokenHash(any())).thenAnswer(call -> sessionRows.stream()
                .filter(s -> s.getTokenHash().equals(call.getArgument(0))).findFirst());
        doAnswer(call -> sessionRows.remove(call.<SessionEntity>getArgument(0))).when(sessions).delete(any());

        when(entries.save(any())).thenAnswer(call -> {
            EntryEntity entry = call.getArgument(0);
            boolean duplicated = entry.getIdempotencyKey() != null && entryRows.stream().anyMatch(other -> other != entry
                    && other.getAccount().getId().equals(entry.getAccount().getId())
                    && entry.getIdempotencyKey().equals(other.getIdempotencyKey()));
            if (duplicated) {
                throw new DataIntegrityViolationException("uk_bank_entries_idempotency");
            }
            return store(entryRows, entry);
        });
        when(entries.findById(any())).thenAnswer(call -> byId(entryRows, call.getArgument(0)));
        when(entries.findByAccountAndIdempotencyKey(any(), any())).thenAnswer(call -> entryRows.stream()
                .filter(e -> e.getAccount().getId().equals(call.<AccountEntity>getArgument(0).getId())
                        && Objects.equals(e.getIdempotencyKey(), call.getArgument(1)))
                .findFirst());
        when(entries.findByAccountOrderByCreatedAtDescIdDesc(any(), any())).thenAnswer(call -> {
            Pageable page = call.getArgument(1);
            List<EntryEntity> mine = entryRows.stream()
                    .filter(e -> e.getAccount().getId().equals(call.<AccountEntity>getArgument(0).getId()))
                    .sorted(Comparator.comparing(EntryEntity::getCreatedAt).thenComparing(EntryEntity::getId).reversed())
                    .collect(Collectors.toList());
            int from = (int) Math.min(page.getOffset(), mine.size());
            int to = Math.min(from + page.getPageSize(), mine.size());
            return new PageImpl<>(mine.subList(from, to), page, mine.size());
        });
        when(entries.findByStatusAndNextNoticeAtLessThanEqual(any(), any())).thenAnswer(call -> entryRows.stream()
                .filter(e -> e.getStatus() == call.<EntryStatus>getArgument(0) && e.getNextNoticeAt() != null
                        && !e.getNextNoticeAt().isAfter(call.<LocalDateTime>getArgument(1)))
                .collect(Collectors.toList()));
        cardsInMemory();
    }

    private void cardsInMemory() {
        when(cards.save(any())).thenAnswer(call -> store(cardRows, call.getArgument(0)));
        when(cards.findById(any())).thenAnswer(call -> byId(cardRows, call.getArgument(0)));
        when(cards.findByNumberHash(any())).thenAnswer(call -> cardRows.stream()
                .filter(c -> c.getNumberHash().equals(call.getArgument(0))).findFirst());
        when(cards.findFirstByAccountAndStatusNot(any(), any())).thenAnswer(call -> cardRows.stream()
                .filter(c -> c.getAccount().getId().equals(call.<AccountEntity>getArgument(0).getId())
                        && c.getStatus() != call.<CardStatus>getArgument(1)).findFirst());
        when(authorizations.save(any())).thenAnswer(call -> store(authorizationRows, call.getArgument(0)));
        when(authorizations.findById(any())).thenAnswer(call -> byId(authorizationRows, call.getArgument(0)));
        when(authorizations.findByMerchantIdAndMerchantReference(any(), any())).thenAnswer(call -> authorizationRows
                .stream().filter(a -> a.getMerchantId().equals(call.getArgument(0))
                        && a.getMerchantReference().equals(call.getArgument(1))).findFirst());
        when(authorizations.findByAuthorizationCodeAndMerchantId(any(), any())).thenAnswer(call -> authorizationRows
                .stream().filter(a -> a.getAuthorizationCode().equals(call.getArgument(0))
                        && a.getMerchantId().equals(call.getArgument(1))).findFirst());
    }

    private <T> T store(List<T> rows, T row) {
        if (ReflectionTestUtils.getField(row, "id") == null) {
            ReflectionTestUtils.setField(row, "id", ids++);
            rows.add(row);
        }
        return row;
    }

    private static <T> Optional<T> byId(List<T> rows, Object id) {
        return rows.stream().filter(row -> id.equals(ReflectionTestUtils.getField(row, "id"))).findFirst();
    }
}
