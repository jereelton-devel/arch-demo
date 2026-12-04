package com.huntercodexs.archdemo.postalcode.client;

import com.huntercodexs.archdemo.postalcode.config.codexsresponser.exception.CodexsResponserException;
import com.huntercodexs.archdemo.postalcode.config.codexsresponser.settings.CodexsResponserSettings;
import com.huntercodexs.archdemo.postalcode.dto.AddressResponseDto;
import lombok.extern.slf4j.Slf4j;
import net.minidev.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
@Slf4j
public class AddressClient {

    @Value("${service.address-search.url}")
    String urlAddressSearch;

    /*Answered to the client instead of the exception message (spec 002, B8: it exposed the URL and network details)*/
    static final String UNAVAILABLE = "address search unavailable";

    private final RestTemplate restTemplate = new RestTemplate();

    public ResponseEntity<AddressResponseDto> addressSearch(String postalCode) {
        String urlAddressSearch = this.urlAddressSearch.replaceFirst("@postal_code", postalCode);
        HttpEntity<JSONObject> httpEntity = new HttpEntity<>(null);

        try {
            return restTemplate.exchange(urlAddressSearch, HttpMethod.GET, httpEntity, AddressResponseDto.class);
        } catch (RuntimeException re) {
            log.error("[EXCEPTION] Address search failed for postal code [" + postalCode + "]: " + re.getMessage());
            throw new CodexsResponserException(CodexsResponserSettings.codexsResponserExpectedErrors.SERVICE_ERROR_ADDRESS_CLIENT, UNAVAILABLE);
        }
    }

}
