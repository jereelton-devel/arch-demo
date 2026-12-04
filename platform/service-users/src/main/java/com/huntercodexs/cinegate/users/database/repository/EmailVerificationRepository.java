package com.huntercodexs.cinegate.users.database.repository;

import com.huntercodexs.cinegate.users.database.model.EmailVerificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmailVerificationRepository extends JpaRepository<EmailVerificationEntity, Long> {

    Optional<EmailVerificationEntity> findByTokenHash(String tokenHash);

    /*Tokens still open (not used nor invalidated): a resend invalidates them*/
    List<EmailVerificationEntity> findByUserIdAndUsedAtIsNull(Long userId);

    /*Latest token of the user: resend interval*/
    Optional<EmailVerificationEntity> findFirstByUserIdOrderByCreatedAtDesc(Long userId);
}
