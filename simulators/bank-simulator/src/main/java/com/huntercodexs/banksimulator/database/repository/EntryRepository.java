package com.huntercodexs.banksimulator.database.repository;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.EntryEntity;
import com.huntercodexs.banksimulator.domain.EntryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EntryRepository extends JpaRepository<EntryEntity, Long> {

    Optional<EntryEntity> findByAccountAndIdempotencyKey(AccountEntity account, String idempotencyKey);

    /*statement: most recent first*/
    Page<EntryEntity> findByAccountOrderByCreatedAtDescIdDesc(AccountEntity account, Pageable pageable);

    /*PIX whose notice to the receiver is due again*/
    List<EntryEntity> findByStatusAndNextNoticeAtLessThanEqual(EntryStatus status, LocalDateTime now);
}
