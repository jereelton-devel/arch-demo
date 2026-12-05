package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.UserId;
import com.huntercodexs.cinegate.order.dto.sales.InvoiceBuyerCallDto;
import com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

@Slf4j
@Component
public class UsersClient {

    static final String USER_PATH = "/huntercodexs/cinegate/service-users/api/users/{id}";
    static final String INVOICE_IDENTITY_PATH =
            "/huntercodexs/cinegate/service-users/api/internal/users/{id}/invoice-identity?orderId={orderId}";

    @Autowired
    RouterClient routerClient;

    public void ensureUserExists(UserId userId) {
        try {
            routerClient.exchange(HttpMethod.GET, USER_PATH, null, String.class, userId.value());
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND && e.getResponseBodyAsString().contains("\"errorCode\"")) {
                throw new ApiException(ApiError.USER_NOT_FOUND);
            }
            log.error("SERVICE-USERS returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        } catch (RestClientException e) {
            log.error("SERVICE-USERS request failed: " + e.getMessage());
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        }
    }

    /**
     * Name and masked CPF of the user (spec 016): checks the CPF before "CPF na nota" and fills the holder of the
     * tickets e-mail. Unknown user -> 5002; other failures -> 5008.
     */
    public UserCallResponseDto summary(UserId userId) {
        try {
            UserCallResponseDto user = routerClient.exchange(HttpMethod.GET, USER_PATH, null,
                    UserCallResponseDto.class, userId.value()).getBody();
            if (user == null) {
                throw new ApiException(ApiError.USERS_SERVICE_FAIL);
            }
            return user;
        } catch (HttpStatusCodeException e) {
            throw failure(e);
        } catch (RestClientException e) {
            log.error("SERVICE-USERS request failed: " + e.getMessage());
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        }
    }

    /**
     * Name and complete CPF for the invoice of an order (spec 016, R4), always with the internal account (internal
     * route). Empty when the user no longer exists or has no CPF: the invoice is issued without buyer. Other
     * failures -> 5008 (the invoice is not issued now, as when SERVICE-INVOICE fails).
     */
    public Optional<InvoiceBuyerCallDto> invoiceIdentity(UserId userId, long orderId) {
        try {
            InvoiceBuyerCallDto buyer = routerClient.exchangeInternal(HttpMethod.GET, INVOICE_IDENTITY_PATH, null,
                    InvoiceBuyerCallDto.class, userId.value(), orderId).getBody();
            if (buyer == null || buyer.getDocument() == null) {
                throw new ApiException(ApiError.USERS_SERVICE_FAIL);
            }
            return Optional.of(buyer);
        } catch (HttpStatusCodeException e) {
            if (hasErrorCode(e, HttpStatus.NOT_FOUND, USER_NOT_FOUND)
                    || hasErrorCode(e, HttpStatus.UNPROCESSABLE_ENTITY, DOCUMENT_MISSING)) {
                log.warn("Order " + orderId + ": user " + userId + " without CPF now; invoice without buyer");
                return Optional.empty();
            }
            log.error("SERVICE-USERS returned " + e.getStatusCode().value() + " for the invoice identity");
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        } catch (RestClientException e) {
            log.error("SERVICE-USERS request failed: " + e.getMessage());
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        }
    }

    static final int USER_NOT_FOUND = 2001;
    static final int DOCUMENT_MISSING = 2011;

    private static boolean hasErrorCode(HttpStatusCodeException e, HttpStatus status, int code) {
        return e.getStatusCode() == status
                && e.getResponseBodyAsString().replace(" ", "").contains("\"errorCode\":" + code);
    }

    private ApiException failure(HttpStatusCodeException e) {
        if (e.getStatusCode() == HttpStatus.NOT_FOUND && e.getResponseBodyAsString().contains("\"errorCode\"")) {
            return new ApiException(ApiError.USER_NOT_FOUND);
        }
        log.error("SERVICE-USERS returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
        return new ApiException(ApiError.USERS_SERVICE_FAIL);
    }
}
