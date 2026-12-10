package com.huntercodexs.banksimulator.database.repository;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<AccountEntity, Long> {

    Optional<AccountEntity> findByBranchAndNumber(String branch, String number);
}
