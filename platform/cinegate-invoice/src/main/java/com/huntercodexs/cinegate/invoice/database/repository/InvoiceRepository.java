package com.huntercodexs.cinegate.invoice.database.repository;

import com.huntercodexs.cinegate.invoice.database.model.InvoiceEntity;
import com.huntercodexs.cinegate.invoice.domain.OrderId;
import com.huntercodexs.cinegate.invoice.domain.PartnerId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<InvoiceEntity, Long> {

    Optional<InvoiceEntity> findByPublicId(String publicId);

    boolean existsByOrderId(OrderId orderId);

    List<InvoiceEntity> findByOrderIdOrderByIdAsc(OrderId orderId);

    List<InvoiceEntity> findAllByOrderByIdAsc();

    List<InvoiceEntity> findByPartnerIdOrderByIdAsc(PartnerId partnerId);

    List<InvoiceEntity> findByPartnerIdAndOrderIdOrderByIdAsc(PartnerId partnerId, OrderId orderId);
}
