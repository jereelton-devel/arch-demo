package com.huntercodexs.cinegate.users.database.repository;

import com.huntercodexs.cinegate.users.database.model.AccountTokenEntity;
import com.huntercodexs.cinegate.users.domain.AccountTokenPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountTokenRepository extends JpaRepository<AccountTokenEntity, Long> {

    Optional<AccountTokenEntity> findByTokenHash(String tokenHash);

    /*Tokens still open of a purpose: a new request or a cancel invalidates them*/
    List<AccountTokenEntity> findByUserIdAndPurposeAndUsedAtIsNull(Long userId, AccountTokenPurpose purpose);

    Optional<AccountTokenEntity> findFirstByUserIdAndPurposeOrderByCreatedAtDesc(Long userId, AccountTokenPurpose purpose);

    /*Removal of the user (FK on users.id)*/
    @Transactional
    @Modifying
    @Query("delete from user_account_tokens t where t.userId = :userId")
    int deleteByUserId(@Param("userId") Long userId);
}
