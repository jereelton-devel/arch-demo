package com.huntercodexs.archdemo.invoice.mapper;

import com.huntercodexs.archdemo.invoice.database.model.InvoiceEntity;
import com.huntercodexs.archdemo.invoice.domain.InvoiceDraft;
import com.huntercodexs.archdemo.invoice.domain.Money;
import com.huntercodexs.archdemo.invoice.domain.OrderId;
import com.huntercodexs.archdemo.invoice.domain.PartnerId;
import com.huntercodexs.archdemo.invoice.dto.InvoiceRequestDto;
import com.huntercodexs.archdemo.invoice.dto.InvoiceResponseDto;

public final class InvoiceMapper {

    private InvoiceMapper() {
    }

    public static InvoiceDraft toDraft(InvoiceRequestDto request) {
        return new InvoiceDraft(OrderId.of(request.getOrderId()), PartnerId.of(request.getPartnerId()),
                Money.of(request.getAmount()), request.getDescription());
    }

    public static InvoiceResponseDto toResponse(InvoiceEntity entity) {
        InvoiceResponseDto response = new InvoiceResponseDto();
        response.setId(entity.getId());
        response.setOrderId(entity.getOrderId().value());
        response.setPartnerId(entity.getPartnerId().value());
        response.setAmount(entity.getAmount().amount());
        response.setDescription(entity.getDescription());
        response.setNumber(entity.getNumber().value());
        response.setVerificationCode(entity.getVerificationCode());
        response.setIssuedAt(entity.getIssuedAt());
        return response;
    }
}
