package com.huntercodexs.cinegate.invoice.mapper;

import com.huntercodexs.cinegate.invoice.database.model.InvoiceEntity;
import com.huntercodexs.cinegate.invoice.domain.Buyer;
import com.huntercodexs.cinegate.invoice.domain.Cpf;
import com.huntercodexs.cinegate.invoice.domain.InvoiceDraft;
import com.huntercodexs.cinegate.invoice.domain.Money;
import com.huntercodexs.cinegate.invoice.domain.OrderId;
import com.huntercodexs.cinegate.invoice.domain.PartnerId;
import com.huntercodexs.cinegate.invoice.dto.BuyerDto;
import com.huntercodexs.cinegate.invoice.dto.InvoiceRequestDto;
import com.huntercodexs.cinegate.invoice.dto.InvoiceResponseDto;

public final class InvoiceMapper {

    private InvoiceMapper() {
    }

    public static InvoiceDraft toDraft(InvoiceRequestDto request) {
        return new InvoiceDraft(OrderId.of(request.getOrderId()), PartnerId.of(request.getPartnerId()),
                Money.of(request.getAmount()), request.getDescription(), toBuyer(request.getBuyer()));
    }

    private static Buyer toBuyer(BuyerDto buyer) {
        return buyer == null ? null : Buyer.of(buyer.getName(), Cpf.of(buyer.getDocument()));
    }

    /*common responses: CPF of the buyer masked*/
    public static InvoiceResponseDto toResponse(InvoiceEntity entity) {
        InvoiceResponseDto response = base(entity);
        entity.buyer().ifPresent(b -> response.setBuyer(new BuyerDto(b.name(), b.document().masked())));
        return response;
    }

    /*internal route of the issuing partner (spec 016, R6): complete CPF; the caller records the access*/
    public static InvoiceResponseDto toFullResponse(InvoiceEntity entity) {
        InvoiceResponseDto response = base(entity);
        entity.buyer().ifPresent(b -> response.setBuyer(new BuyerDto(b.name(), b.document().value())));
        return response;
    }

    private static InvoiceResponseDto base(InvoiceEntity entity) {
        InvoiceResponseDto response = new InvoiceResponseDto();
        response.setId(entity.getPublicId());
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
