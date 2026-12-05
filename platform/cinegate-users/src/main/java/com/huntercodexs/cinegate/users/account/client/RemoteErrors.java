package com.huntercodexs.cinegate.users.account.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.cinegate.users.config.error.ApiErrorDto;
import org.springframework.web.client.HttpStatusCodeException;

import java.io.IOException;

/*Error body {"errorCode","message"} of another service (null when the body is not in that format)*/
final class RemoteErrors {

    private static final ObjectMapper JSON = new ObjectMapper();

    private RemoteErrors() {
    }

    static Integer errorCode(HttpStatusCodeException e) {
        try {
            ApiErrorDto error = JSON.readValue(e.getResponseBodyAsString(), ApiErrorDto.class);
            return error == null || error.getErrorCode() == 0 ? null : error.getErrorCode();
        } catch (IOException | RuntimeException invalid) {
            return null;
        }
    }
}
