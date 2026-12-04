package com.huntercodexs.archdemo.authorizator.customer.repository;

import com.huntercodexs.archdemo.authorizator.customer.model.CustomerCredentialEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomerCredentialRepository extends JpaRepository<CustomerCredentialEntity, Long> {

    Optional<CustomerCredentialEntity> findByUserId(Long userId);

    Optional<CustomerCredentialEntity> findByEmail(String email);

    boolean existsByUserIdOrEmail(Long userId, String email);
}
