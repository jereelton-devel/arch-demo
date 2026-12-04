package com.huntercodexs.archdemo.order.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.huntercodexs.archdemo.order.config.error.ApiErrorDto;

import java.io.IOException;

/**
 * Reads the {"errorCode", "message"} body returned by the other services.
 */
final class SalesErrors {

    private static final ObjectMapper JSON = new ObjectMapper();

    private SalesErrors() {
    }

    static ApiErrorDto parse(String body) {
        try {
            return JSON.readValue(body, ApiErrorDto.class);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
