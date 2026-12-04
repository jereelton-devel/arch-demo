package com.huntercodexs.archdemo.order.client;

import com.huntercodexs.archdemo.order.config.error.ApiError;
import com.huntercodexs.archdemo.order.config.error.ApiException;
import com.huntercodexs.archdemo.order.config.router.RouterClient;
import com.huntercodexs.archdemo.order.domain.InvoiceNumber;
import com.huntercodexs.archdemo.order.domain.Money;
import com.huntercodexs.archdemo.order.domain.PartnerId;
import com.huntercodexs.archdemo.order.dto.sales.InvoiceCallRequestDto;
import com.huntercodexs.archdemo.order.dto.sales.InvoiceCallResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

/**
 * Issues the invoice of a paid order through SERVICE-INVOICE (via ROUTER), on behalf of the partner.
 */
@Slf4j
@Component
public class InvoiceClient {

    static final String INVOICES_PATH = "/huntercodexs/arch-demo/service-invoice/api/invoices";

    @Autowired
    RouterClient routerClient;

    public InvoiceNumber issue(long orderId, PartnerId partnerId, Money amount, String description) {
        InvoiceCallRequestDto request = new InvoiceCallRequestDto(orderId, partnerId.value(), amount.amount(),
                description);
        try {
            InvoiceCallResponseDto response = routerClient.exchange(HttpMethod.POST, INVOICES_PATH, request,
                    InvoiceCallResponseDto.class).getBody();
            if (response == null || response.getNumber() == null) {
                throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
            }
            return InvoiceNumber.of(response.getNumber());
        } catch (HttpStatusCodeException e) {
            log.error("SERVICE-INVOICE returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        } catch (RestClientException | IllegalArgumentException e) {
            log.error("SERVICE-INVOICE request failed: " + e.getMessage());
            throw new ApiException(ApiError.INVOICE_SERVICE_FAIL);
        }
    }
}
