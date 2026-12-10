package com.huntercodexs.banksimulator.database.repository;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.model.CardEntity;
import com.huntercodexs.banksimulator.domain.CardStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CardRepository extends JpaRepository<CardEntity, Long> {

    /** The card of the account that is not canceled (at most one). */
    Optional<CardEntity> findFirstByAccountAndStatusNot(AccountEntity account, CardStatus status);

    Optional<CardEntity> findByNumberHash(String numberHash);
}
