package com.huntercodexs.archdemo.order.client;

import com.huntercodexs.archdemo.order.config.error.ApiError;
import com.huntercodexs.archdemo.order.config.error.ApiErrorDto;
import com.huntercodexs.archdemo.order.config.error.ApiException;
import com.huntercodexs.archdemo.order.config.router.RouterClient;
import com.huntercodexs.archdemo.order.domain.Money;
import com.huntercodexs.archdemo.order.domain.PaymentId;
import com.huntercodexs.archdemo.order.domain.PaymentResult;
import com.huntercodexs.archdemo.order.dto.OrderPaymentRequestDto;
import com.huntercodexs.archdemo.order.dto.sales.PaymentCallRequestDto;
import com.huntercodexs.archdemo.order.dto.sales.PaymentCallResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

import java.time.LocalDateTime;
import java.util.function.Supplier;

/**
 * Charges the order through SERVICE-PAYMENT (via ROUTER).
 */
@Slf4j
@Component
public class PaymentClient {

    static final String PAYMENTS_PATH = "/huntercodexs/arch-demo/service-payment/api/payments";
    static final String PAYMENT_PATH = PAYMENTS_PATH + "/{id}";
    static final String REFUND_PATH = "/huntercodexs/arch-demo/service-payment/api/internal/payments/{id}/refund";
    private static final String PIX = "PIX";

    @Autowired
    RouterClient routerClient;

    /** expiresAt: PIX only, the QR code cannot be paid after the seat reservation ends (may be null). */
    public PaymentResult pay(long orderId, Money amount, OrderPaymentRequestDto payment, LocalDateTime expiresAt) {
        PaymentCallRequestDto request = new PaymentCallRequestDto(orderId, amount.amount(), payment.getMethod(),
                payment.getCardToken(), PIX.equals(payment.getMethod()) ? expiresAt : null);
        PaymentCallResponseDto response;
        try {
            response = routerClient.exchange(HttpMethod.POST, PAYMENTS_PATH, request, PaymentCallResponseDto.class)
                    .getBody();
        } catch (HttpStatusCodeException e) {
            throw translate(e);
        } catch (RestClientException e) {
            log.error("SERVICE-PAYMENT request failed: " + e.getMessage());
            throw new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
        }
        if (response == null || response.getId() == null || response.getStatus() == null) {
            log.error("Unexpected SERVICE-PAYMENT response");
            throw new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
        }
        PaymentId paymentId = PaymentId.of(response.getId());
        switch (response.getStatus()) {
            case "APPROVED":
                return PaymentResult.approved(paymentId);
            case "PENDING":
                if (response.getPixQrCode() == null) {
                    log.error("SERVICE-PAYMENT returned a pending payment without QR code");
                    throw new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
                }
                return PaymentResult.pending(paymentId, response.getPixQrCode(), response.getExpiresAt());
            default:
                return PaymentResult.refused(paymentId, response.getRefusalReason());
        }
    }

    /** Current state of a payment (reconciliation of a pending PIX whose callback was lost). */
    public PaymentResult find(PaymentId paymentId) {
        PaymentCallResponseDto response = call(() -> routerClient.exchange(HttpMethod.GET, PAYMENT_PATH, null,
                PaymentCallResponseDto.class, paymentId.value()).getBody());
        try {
            return PaymentResult.of(paymentId, PaymentResult.Status.valueOf(response.getStatus()));
        } catch (IllegalArgumentException | NullPointerException e) {
            log.error("Unexpected SERVICE-PAYMENT status: " + response.getStatus());
            throw new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
        }
    }

    /** Refund of an approved payment (internal route, idempotent in SERVICE-PAYMENT). */
    public void refund(PaymentId paymentId) {
        call(() -> routerClient.exchangeInternal(HttpMethod.POST, REFUND_PATH, null, PaymentCallResponseDto.class,
                paymentId.value()).getBody());
    }

    private static PaymentCallResponseDto call(Supplier<PaymentCallResponseDto> request) {
        PaymentCallResponseDto response;
        try {
            response = request.get();
        } catch (HttpStatusCodeException e) {
            log.error("SERVICE-PAYMENT returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
            throw new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
        } catch (RestClientException e) {
            log.error("SERVICE-PAYMENT request failed: " + e.getMessage());
            throw new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
        }
        if (response == null) {
            throw new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
        }
        return response;
    }

    private static ApiException translate(HttpStatusCodeException e) {
        ApiErrorDto error = SalesErrors.parse(e.getResponseBodyAsString());
        int code = error == null ? 0 : error.getErrorCode();
        if (code == 6000 || code == 6003) {
            return new ApiException(ApiError.INVALID_DATA, error.getMessage());
        }
        if (code == 6002) {
            return new ApiException(ApiError.ORDER_NOT_PAYABLE, error.getMessage());
        }
        log.error("SERVICE-PAYMENT returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
        return new ApiException(ApiError.PAYMENT_SERVICE_FAIL);
    }
}
