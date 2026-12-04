package com.huntercodexs.archdemo.invoice.service;

import com.huntercodexs.archdemo.invoice.config.error.ApiError;
import com.huntercodexs.archdemo.invoice.config.error.ApiException;
import com.huntercodexs.archdemo.invoice.database.model.InvoiceEntity;
import com.huntercodexs.archdemo.invoice.database.repository.InvoiceRepository;
import com.huntercodexs.archdemo.invoice.domain.InvoiceDraft;
import com.huntercodexs.archdemo.invoice.domain.OrderId;
import com.huntercodexs.archdemo.invoice.dto.InvoiceRequestDto;
import com.huntercodexs.archdemo.invoice.dto.InvoiceResponseDto;
import com.huntercodexs.archdemo.invoice.issuer.InvoiceIssuer;
import com.huntercodexs.archdemo.invoice.mapper.InvoiceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Issues the invoice of an order through the issuer and keeps it. One invoice per order.
 */
@Service
public class InvoiceService {

    @Autowired
    InvoiceRepository repository;

    @Autowired
    InvoiceIssuer issuer;

    public InvoiceResponseDto issue(InvoiceRequestDto request) {
        InvoiceDraft draft = InvoiceMapper.toDraft(request);
        if (repository.existsByOrderId(draft.getOrderId())) {
            throw new ApiException(ApiError.INVOICE_ALREADY_ISSUED);
        }
        InvoiceEntity invoice = InvoiceEntity.issued(draft, issuer.issue(draft),
                LocalDateTime.now(ZoneOffset.UTC).withNano(0));
        try {
            return InvoiceMapper.toResponse(repository.save(invoice));
        } catch (DataIntegrityViolationException e) {
            /*concurrent issue for the same order (unique key uk_invoices_order): same answer as the check above*/
            throw new ApiException(ApiError.INVOICE_ALREADY_ISSUED);
        }
    }

    public InvoiceResponseDto get(Long id) {
        return repository.findById(id)
                .map(InvoiceMapper::toResponse)
                .orElseThrow(() -> new ApiException(ApiError.INVOICE_NOT_FOUND));
    }

    public List<InvoiceResponseDto> list(Long orderId) {
        List<InvoiceEntity> invoices = orderId == null
                ? repository.findAllByOrderByIdAsc()
                : repository.findByOrderIdOrderByIdAsc(OrderId.of(orderId));
        return invoices.stream().map(InvoiceMapper::toResponse).collect(Collectors.toList());
    }
}
