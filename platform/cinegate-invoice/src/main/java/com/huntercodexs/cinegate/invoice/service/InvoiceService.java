package com.huntercodexs.cinegate.invoice.service;

import com.huntercodexs.cinegate.invoice.config.error.ApiError;
import com.huntercodexs.cinegate.invoice.config.error.ApiException;
import com.huntercodexs.cinegate.invoice.database.model.InvoiceEntity;
import com.huntercodexs.cinegate.invoice.database.model.PersonalDataAccessLogEntity;
import com.huntercodexs.cinegate.invoice.database.repository.InvoiceRepository;
import com.huntercodexs.cinegate.invoice.database.repository.PersonalDataAccessLogRepository;
import com.huntercodexs.cinegate.invoice.domain.InvoiceDraft;
import com.huntercodexs.cinegate.invoice.domain.OrderId;
import com.huntercodexs.cinegate.invoice.domain.PartnerId;
import com.huntercodexs.cinegate.invoice.dto.InvoiceRequestDto;
import com.huntercodexs.cinegate.invoice.dto.InvoiceResponseDto;
import com.huntercodexs.cinegate.invoice.issuer.InvoiceIssuer;
import com.huntercodexs.cinegate.invoice.mapper.InvoiceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Autowired
    PersonalDataAccessLogRepository accessLog;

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

    public InvoiceResponseDto get(String id) {
        return repository.findByPublicId(id)
                .map(InvoiceMapper::toResponse)
                .orElseThrow(() -> new ApiException(ApiError.INVOICE_NOT_FOUND));
    }

    /**
     * Invoice with the complete buyer CPF for the partner on whose behalf it was issued (spec 016, R6/R7). Another
     * partner gets 7001, as if it did not exist. Every answer with a buyer is recorded (without the CPF).
     */
    @Transactional
    public InvoiceResponseDto getForPartner(String id, String partnerId, String accessCode) {
        PartnerId partner = PartnerId.of(partnerId);
        InvoiceEntity invoice = repository.findByPublicId(id)
                .filter(found -> found.issuedOnBehalfOf(partner))
                .orElseThrow(() -> new ApiException(ApiError.INVOICE_NOT_FOUND));
        if (invoice.buyer().isPresent()) {
            accessLog.save(PersonalDataAccessLogEntity.invoiceToPartner(invoice.getId(), partner.value(), accessCode,
                    LocalDateTime.now(ZoneOffset.UTC).withNano(0)));
        }
        return InvoiceMapper.toFullResponse(invoice);
    }

    /** Invoices issued on behalf of the partner (optionally of one order), buyer masked (spec 016, R6). */
    public List<InvoiceResponseDto> listForPartner(String partnerId, String orderId) {
        PartnerId partner = PartnerId.of(partnerId);
        List<InvoiceEntity> invoices = orderId == null
                ? repository.findByPartnerIdOrderByIdAsc(partner)
                : repository.findByPartnerIdAndOrderIdOrderByIdAsc(partner, OrderId.of(orderId));
        return invoices.stream().map(InvoiceMapper::toResponse).collect(Collectors.toList());
    }

    public List<InvoiceResponseDto> list(String orderId) {
        List<InvoiceEntity> invoices = orderId == null
                ? repository.findAllByOrderByIdAsc()
                : repository.findByOrderIdOrderByIdAsc(OrderId.of(orderId));
        return invoices.stream().map(InvoiceMapper::toResponse).collect(Collectors.toList());
    }
}
