package com.huntercodexs.cinegate.invoice.database.repository;

import com.huntercodexs.cinegate.invoice.database.model.InvoiceEntity;
import com.huntercodexs.cinegate.invoice.domain.OrderId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceRepository extends JpaRepository<InvoiceEntity, Long> {

    boolean existsByOrderId(OrderId orderId);

    List<InvoiceEntity> findByOrderIdOrderByIdAsc(OrderId orderId);

    List<InvoiceEntity> findAllByOrderByIdAsc();
}
