package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.InvoiceNumber;
import com.huntercodexs.cinegate.order.domain.Money;
import com.huntercodexs.cinegate.order.domain.PartnerId;
import com.huntercodexs.cinegate.order.dto.sales.InvoiceBuyerCallDto;
import com.huntercodexs.cinegate.order.dto.sales.InvoiceCallRequestDto;
import com.huntercodexs.cinegate.order.dto.sales.InvoiceCallResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

/**
 * Issues the invoice of a paid order through SERVICE-INVOICE (via ROUTER), on behalf of the partner.
 */
@Slf4j
@Component
public class InvoiceClient {

    static final String INVOICES_PATH = "/huntercodexs/cinegate/service-invoice/api/invoices";

    static final int ALREADY_ISSUED = 7002;

    @Autowired
    RouterClient routerClient;

    public InvoiceNumber issue(long orderId, PartnerId partnerId, Money amount, String description) {
        return issue(orderId, partnerId, amount, description, null);
    }

    /** buyer: spec 016, only when the customer asked for the CPF on the invoice (null = invoice without buyer). */
    public InvoiceNumber issue(long orderId, PartnerId partnerId, Money amount, String description,
                               InvoiceBuyerCallDto buyer) {
        InvoiceCallRequestDto request = new InvoiceCallRequestDto(orderId, partnerId.value(), amount.amount(),
                description, buyer);
        try {
            InvoiceCallResponseDto response = routerClient.exchange(HttpMethod.POST, INVOICES_PATH, request,
                    InvoiceCallResponseDto.class).getBody();
            if (response == null || response.getNumber() == null) {
                throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
            }
            return InvoiceNumber.of(response.getNumber());
        } catch (HttpStatusCodeException e) {
            if (isAlreadyIssued(e)) {
                /*an earlier call issued it but the order was not updated (e.g. failure after the call): reuse it*/
                return existingInvoice(orderId);
            }
            log.error("SERVICE-INVOICE returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        } catch (RestClientException | IllegalArgumentException e) {
            log.error("SERVICE-INVOICE request failed: " + e.getMessage());
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        }
    }

    /*SERVICE-INVOICE 409 7002: the order already has an invoice*/
    static boolean isAlreadyIssued(HttpStatusCodeException e) {
        return e.getStatusCode() == HttpStatus.CONFLICT
                && e.getResponseBodyAsString().replace(" ", "").contains("\"errorCode\":" + ALREADY_ISSUED);
    }

    private InvoiceNumber existingInvoice(long orderId) {
        try {
            InvoiceCallResponseDto[] invoices = routerClient.exchange(HttpMethod.GET, INVOICES_PATH + "?orderId={orderId}",
                    null, InvoiceCallResponseDto[].class, orderId).getBody();
            if (invoices == null || invoices.length == 0 || invoices[0].getNumber() == null) {
                throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
            }
            log.info("Order " + orderId + " already had invoice " + invoices[0].getNumber() + ": reused");
            return InvoiceNumber.of(invoices[0].getNumber());
        } catch (RestClientException | IllegalArgumentException e) {
            log.error("SERVICE-INVOICE lookup of the existing invoice failed: " + e.getMessage());
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        }
    }
}
