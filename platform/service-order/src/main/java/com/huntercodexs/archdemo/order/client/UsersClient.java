package com.huntercodexs.archdemo.order.client;

import com.huntercodexs.archdemo.order.config.error.ApiError;
import com.huntercodexs.archdemo.order.config.error.ApiException;
import com.huntercodexs.archdemo.order.config.router.RouterClient;
import com.huntercodexs.archdemo.order.domain.UserId;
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

    static final String USER_PATH = "/huntercodexs/arch-demo/service-users/api/users/{id}";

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
}
