package com.huntercodexs.archdemo.partnerintegration.database.repository;

import com.huntercodexs.archdemo.partnerintegration.database.model.PartnerEventEntity;
import com.huntercodexs.archdemo.partnerintegration.domain.PartnerEventStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerEventRepository extends JpaRepository<PartnerEventEntity, Long> {

    Optional<PartnerEventEntity> findByPartnerIdAndEventId(Long partnerId, String eventId);

    List<PartnerEventEntity> findTop50ByStatusAndReceivedAtBeforeOrderByIdAsc(PartnerEventStatus status,
                                                                             LocalDateTime receivedBefore);
}
