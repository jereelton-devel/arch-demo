package com.huntercodexs.cinegate.partnerintegration.invoice;

import com.huntercodexs.cinegate.partnerintegration.config.error.ApiError;
import com.huntercodexs.cinegate.partnerintegration.config.error.ApiException;
import com.huntercodexs.cinegate.partnerintegration.config.router.RouterClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;
import java.util.List;

/**
 * Invoices of a partner in CINEGATE-INVOICE (spec 016, R6), through the internal routes (internal account). The
 * partner id always comes from the partner credential, never from the request.
 */
@Slf4j
@Component
public class InvoiceClient {

    static final String INTERNAL = "/huntercodexs/api/v1/cinegate/internal/invoices";
    static final String LIST_PATH = INTERNAL + "?partnerId={partnerId}";
    static final String LIST_BY_ORDER_PATH = INTERNAL + "?partnerId={partnerId}&orderId={orderId}";
    static final String FULL_PATH = INTERNAL + "/{id}/full?partnerId={partnerId}";

    static final int INVOICE_NOT_FOUND = 7001;

    @Autowired
    RouterClient routerClient;

    public List<PartnerInvoiceDto> list(String partnerId, String orderId) {
        try {
            PartnerInvoiceDto[] invoices = orderId == null
                    ? routerClient.exchangeInternal(HttpMethod.GET, LIST_PATH, null, PartnerInvoiceDto[].class,
                    partnerId).getBody()
                    : routerClient.exchangeInternal(HttpMethod.GET, LIST_BY_ORDER_PATH, null, PartnerInvoiceDto[].class,
                    partnerId, orderId).getBody();
            if (invoices == null) {
                throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
            }
            return Arrays.asList(invoices);
        } catch (HttpStatusCodeException e) {
            log.error("CINEGATE-INVOICE returned " + e.getStatusCode().value() + " listing the invoices of partner "
                    + partnerId);
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        } catch (RestClientException e) {
            log.error("CINEGATE-INVOICE request failed: " + e.getMessage());
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        }
    }

    /** Invoice with the complete buyer; another partner's or unknown -> 8012 (CINEGATE-INVOICE records the access). */
    public PartnerInvoiceDto full(String id, String partnerId) {
        try {
            PartnerInvoiceDto invoice = routerClient.exchangeInternal(HttpMethod.GET, FULL_PATH, null,
                    PartnerInvoiceDto.class, id, partnerId).getBody();
            if (invoice == null) {
                throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
            }
            return invoice;
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND
                    && e.getResponseBodyAsString().replace(" ", "").contains("\"errorCode\":" + INVOICE_NOT_FOUND)) {
                throw new ApiException(ApiError.INVOICE_NOT_FOUND);
            }
            log.error("CINEGATE-INVOICE returned " + e.getStatusCode().value() + " for invoice " + id);
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        } catch (RestClientException e) {
            log.error("CINEGATE-INVOICE request failed: " + e.getMessage());
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        }
    }
}
