package com.huntercodexs.archdemo.mailer.client;

import com.huntercodexs.archdemo.mailer.config.error.ApiError;
import com.huntercodexs.archdemo.mailer.config.error.ApiException;
import com.huntercodexs.archdemo.mailer.config.router.RouterClient;
import com.huntercodexs.archdemo.mailer.dto.UserDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
public class UsersClient {

    static final String USER_PATH = "/huntercodexs/arch-demo/service-users/api/users/{id}";

    @Autowired
    RouterClient routerClient;

    public UserDto getUser(Long userId) {
        try {
            ResponseEntity<UserDto> response = routerClient.exchange(HttpMethod.GET, USER_PATH, null, UserDto.class, userId);
            if (response.getBody() == null || response.getBody().getEmail() == null) {
                throw new ApiException(ApiError.USER_NOT_FOUND);
            }
            return response.getBody();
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
