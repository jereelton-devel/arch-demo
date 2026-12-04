package com.huntercodexs.cinegate.partnerintegration.config.cinegate;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Slf4j
@Service
public class AliveService {

    @Value("${eureka.security.login}")
    String basicAuthService;

    public String alive(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization == null) {
            return null;
        }
        try {
            String basicAuthRequest = new String(
                    Base64.getDecoder().decode(authorization.replaceFirst("Basic ", "").trim()),
                    StandardCharsets.UTF_8);
            if (basicAuthRequest.equals(basicAuthService)) {
                return "alive";
            }
        } catch (IllegalArgumentException e) {
            log.warn("Invalid basic auth on service status request");
        }
        return null;
    }

}
