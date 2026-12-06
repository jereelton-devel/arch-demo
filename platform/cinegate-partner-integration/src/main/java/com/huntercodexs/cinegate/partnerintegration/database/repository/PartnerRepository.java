package com.huntercodexs.cinegate.partnerintegration.database.repository;

import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerRepository extends JpaRepository<PartnerEntity, Long> {

    List<PartnerEntity> findAllByOrderByIdAsc();

    Optional<PartnerEntity> findByCode(String code);

    Optional<PartnerEntity> findByPublicId(String publicId);
}
