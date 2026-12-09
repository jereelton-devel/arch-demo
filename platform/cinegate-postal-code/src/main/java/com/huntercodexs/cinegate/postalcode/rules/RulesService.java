package com.huntercodexs.cinegate.postalcode.rules;

import com.huntercodexs.cinegate.postalcode.config.correlation.CorrelationIdInterceptor;
import com.huntercodexs.cinegate.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.cinegate.postalcode.dto.RulesRequestDto;
import com.huntercodexs.cinegate.postalcode.dto.RulesResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import javax.servlet.http.HttpServletRequest;
import java.util.Objects;

import static com.huntercodexs.cinegate.postalcode.config.codexsresponser.settings.CodexsResponserSettings.codexsResponserExpectedErrors.*;

@RefreshScope
@Service
@Transactional
@Slf4j
public class RulesService {

    @Value("${service.rules.url}")
    String rulesUrl;

    @Value("${router.access-code}")
    String accessCode;

    @Autowired
    HttpServletRequest httpServletRequest;

    /*call to the platform (through the ROUTER): carries the correlation id (spec 040)*/
    private final RestTemplate restTemplate = withCorrelationId(new RestTemplate());

    static RestTemplate withCorrelationId(RestTemplate restTemplate) {
        restTemplate.getInterceptors().add(new CorrelationIdInterceptor());
        return restTemplate;
    }

    private String getAccessToken() {
        /*Get OAuth2 Access Token*/
        return httpServletRequest.getHeader("Authorization");
    }

    private HttpHeaders httpRequestHeaders() {
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        String accessToken = getAccessToken();
        if (accessToken != null) {
            httpHeaders.set("Authorization", accessToken);
        }
        httpHeaders.set("Access-Code", accessCodeOf(httpServletRequest.getHeader("Access-Code"), accessCode));
        return httpHeaders;
    }

    /**
     * Access-Code forwarded to the RULES call: the one received with the token, since the router requires the token
     * to belong to the client of the Access-Code (spec 015). The configured one is only a fallback.
     */
    static String accessCodeOf(String received, String fallback) {
        return received == null || received.trim().isEmpty() ? fallback : received;
    }

    public void isRulesValid(String code, String serviceId) {

        RulesRequestDto rulesRequestDto = new RulesRequestDto();
        rulesRequestDto.setRulesCode(code);
        rulesRequestDto.setServiceId(serviceId);

        HttpEntity<RulesRequestDto> httpEntity = new HttpEntity<>(rulesRequestDto, httpRequestHeaders());
        ResponseEntity<RulesResponseDto> response = null;

        try {
            response = restTemplate.postForEntity(rulesUrl, httpEntity, RulesResponseDto.class);
        } catch (HttpStatusCodeException he) {
            log.error("Rules Server Contact Failed: " + he.getStatusCode().value());
            if (he.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                throw new CodexsResponserException(SERVICE_ERROR_ACCESS_DENIED);
            }
            throw new CodexsResponserException(SERVICE_ERROR_RULES_FAIL);
        } catch (RuntimeException re) {
            log.error("Rules Server Contact Failed: " + re.getMessage());
            throw new CodexsResponserException(SERVICE_ERROR_RULES_FAIL);
        }

        if (!Objects.requireNonNull(response.getBody()).getStatus()) {
            log.error("Invalid Rules: " + response.getBody().getMessage());
            throw new CodexsResponserException(SERVICE_ERROR_RULES_NOK);
        }

    }

}
