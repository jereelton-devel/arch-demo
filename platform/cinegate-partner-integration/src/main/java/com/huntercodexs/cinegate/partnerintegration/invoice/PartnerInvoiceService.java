package com.huntercodexs.cinegate.partnerintegration.invoice;

import com.huntercodexs.cinegate.partnerintegration.domain.PublicId;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiError;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.PartnerScope;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * The partner reads the invoices issued on its behalf (spec 016, R6). Only with a partner credential (the ROUTER
 * injects X-Partner-Code); the partner is the one of the credential, so another partner's invoice is never reached.
 * The list shows the buyer CPF masked (minimum necessary); the detail of one invoice shows it complete, because the
 * partner is the issuer (CINEGATE-INVOICE records each access).
 */
@Service
public class PartnerInvoiceService {

    private final PartnerRepository partners;
    private final InvoiceClient invoices;

    public PartnerInvoiceService(PartnerRepository partners, InvoiceClient invoices) {
        this.partners = partners;
        this.invoices = invoices;
    }

    public List<PartnerInvoiceDto> list(PartnerScope scope, String orderId) {
        if (orderId != null && !PublicId.isValid(orderId)) {
            throw new IllegalArgumentException("invalid orderId: " + orderId);
        }
        return invoices.list(caller(scope).getPublicId(), orderId);
    }

    public PartnerInvoiceDto get(PartnerScope scope, String id) {
        return invoices.full(id, caller(scope).getPublicId());
    }

    private PartnerEntity caller(PartnerScope scope) {
        if (!scope.isPartner()) {
            throw new ApiException(ApiError.PARTNER_FORBIDDEN);
        }
        return partners.findByCode(scope.partnerCode()).orElseThrow(() -> new ApiException(ApiError.PARTNER_FORBIDDEN));
    }
}
