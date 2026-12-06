package com.huntercodexs.cinegate.authorizator.customer.repository;

import com.huntercodexs.cinegate.authorizator.customer.model.CustomerCredentialEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomerCredentialRepository extends JpaRepository<CustomerCredentialEntity, Long> {

    Optional<CustomerCredentialEntity> findByUserId(String userId);

    Optional<CustomerCredentialEntity> findByEmail(String email);

    boolean existsByUserIdOrEmail(String userId, String email);
}
