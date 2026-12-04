package com.huntercodexs.archdemo.order.database.repository;

import com.huntercodexs.archdemo.order.database.model.ProcessedPartnerEventEntity;
import com.huntercodexs.archdemo.order.domain.PartnerId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProcessedPartnerEventRepository extends JpaRepository<ProcessedPartnerEventEntity, Long> {

    boolean existsByPartnerIdAndEventId(PartnerId partnerId, String eventId);
}
