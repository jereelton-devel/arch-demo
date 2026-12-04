package com.huntercodexs.cinegate.partnersimulator.config.security;

import com.huntercodexs.cinegate.partnersimulator.config.error.ApiError;
import com.huntercodexs.cinegate.partnersimulator.config.error.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * The simulated partner only answers callers that present its API key (header X-Api-Key), like a real partner system.
 */
@Component
public class ApiKeyInterceptor extends HandlerInterceptorAdapter {

    static final String HEADER = "X-Api-Key";

    private final byte[] apiKey;

    public ApiKeyInterceptor(@Value("${partner.api-key}") String apiKey) {
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String received = request.getHeader(HEADER);
        if (received == null || !MessageDigest.isEqual(apiKey, received.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(ApiError.UNAUTHORIZED);
        }
        return true;
    }
}
