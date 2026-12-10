package com.huntercodexs.banksimulator.database.repository;

import com.huntercodexs.banksimulator.database.model.CardAuthorizationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CardAuthorizationRepository extends JpaRepository<CardAuthorizationEntity, Long> {

    Optional<CardAuthorizationEntity> findByMerchantIdAndMerchantReference(String merchantId, String merchantReference);

    Optional<CardAuthorizationEntity> findByAuthorizationCodeAndMerchantId(String authorizationCode, String merchantId);
}
