package com.huntercodexs.archdemo.useraddresses.client;

import com.huntercodexs.archdemo.useraddresses.config.error.ApiError;
import com.huntercodexs.archdemo.useraddresses.config.error.ApiException;
import com.huntercodexs.archdemo.useraddresses.config.router.RouterClient;
import com.huntercodexs.archdemo.useraddresses.dto.CepRequestDto;
import com.huntercodexs.archdemo.useraddresses.dto.CepResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;

/**
 * Postal code lookup through SERVICE-POSTAL-CODE (which uses ViaCEP and its own cache).
 */
@Slf4j
@Component
public class CepClient {

    static final String CEP_PATH = "/huntercodexs/arch-demo/service-postal-code/api/address";

    @Autowired
    RouterClient routerClient;

    @Value("${service.cep.rules-code}")
    String rulesCode;

    public CepResponseDto lookup(String postalCode) {
        try {
            ResponseEntity<CepResponseDto> response = routerClient.exchange(
                    HttpMethod.POST, CEP_PATH, new CepRequestDto(rulesCode, postalCode, ""), CepResponseDto.class);
            if (response.getBody() == null || response.getBody().getCep() == null) {
                throw new ApiException(ApiError.POSTAL_CODE_NOT_FOUND);
            }
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND && e.getResponseBodyAsString().contains("\"errorCode\"")) {
                throw new ApiException(ApiError.POSTAL_CODE_NOT_FOUND);
            }
            log.error("SERVICE-POSTAL-CODE returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
            throw new ApiException(ApiError.CEP_SERVICE_FAIL);
        } catch (RestClientException e) {
            log.error("SERVICE-POSTAL-CODE request failed: " + e.getMessage());
            throw new ApiException(ApiError.CEP_SERVICE_FAIL);
        }
    }
}
