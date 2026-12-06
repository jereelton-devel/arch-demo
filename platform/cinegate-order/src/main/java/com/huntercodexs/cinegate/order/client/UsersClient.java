package com.huntercodexs.cinegate.order.client;

import com.huntercodexs.cinegate.order.config.error.ApiError;
import com.huntercodexs.cinegate.order.config.error.ApiException;
import com.huntercodexs.cinegate.order.config.router.RouterClient;
import com.huntercodexs.cinegate.order.domain.UserId;
import com.huntercodexs.cinegate.order.dto.sales.UserCallResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;


@Slf4j
@Component
public class UsersClient {

    static final String USER_PATH = "/huntercodexs/api/v1/cinegate/users/{id}";

    @Autowired
    RouterClient routerClient;

    public void ensureUserExists(UserId userId) {
        try {
            routerClient.exchange(HttpMethod.GET, USER_PATH, null, String.class, userId.value());
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND && e.getResponseBodyAsString().contains("\"errorCode\"")) {
                throw new ApiException(ApiError.USER_NOT_FOUND);
            }
            log.error("CINEGATE-USERS returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        } catch (RestClientException e) {
            log.error("CINEGATE-USERS request failed: " + e.getMessage());
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        }
    }

    /**
     * Name and masked CPF of the user (spec 016): fills the holder of the tickets e-mail. Unknown user -> 5002; other
     * failures -> 5008.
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
            log.error("CINEGATE-USERS request failed: " + e.getMessage());
            throw new ApiException(ApiError.USERS_SERVICE_FAIL);
        }
    }

    private ApiException failure(HttpStatusCodeException e) {
        if (e.getStatusCode() == HttpStatus.NOT_FOUND && e.getResponseBodyAsString().contains("\"errorCode\"")) {
            return new ApiException(ApiError.USER_NOT_FOUND);
        }
        log.error("CINEGATE-USERS returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
        return new ApiException(ApiError.USERS_SERVICE_FAIL);
    }
}
